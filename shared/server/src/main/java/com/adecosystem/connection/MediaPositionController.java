package com.adecosystem.connection;

import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Media-owned page positions. The platform may read them only under a current site grant. */
@RestController
public class MediaPositionController {
    private final JdbcTemplate db;
    private final MediaConnectionAccess access;
    private final SiteConnection connection;
    public MediaPositionController(JdbcTemplate db,MediaConnectionAccess access,SiteConnection connection) {
        this.db=db; this.access=access; this.connection=connection;
    }
    public record Input(String name,String mountPoint,String format,String size,String status) {}
    public record Grant(UUID request,String token,String apiKey) {
        @Override public String toString() { return "PositionGrant[redacted]"; }
    }
    @GetMapping("/api/ad-positions")
    public Map<String,Object> list(Principal principal) {
        access.requireAdministrator(principal);
        return reply(Map.of("positions",rows(),"mounts",db.queryForList("SELECT * FROM media_position_mounts ORDER BY code")));
    }
    @PutMapping("/api/ad-positions/{code}")
    @Transactional
    public Map<String,Object> save(@PathVariable String code,@RequestBody Input input,Principal principal) {
        access.requireAdministrator(principal);
        if(input==null || code==null || !code.matches("[a-z][a-z0-9-]{0,63}") || input.name()==null || input.name().isBlank() || input.name().length()>100
            || input.mountPoint()==null
            || !Set.of("ACTIVE","DISABLED").contains(Objects.toString(input.status(),""))) throw bad("请填写有效的名称、页面位置及状态");
        var mounts=db.queryForList("SELECT format,size FROM media_position_mounts WHERE code=?",input.mountPoint());
        if(mounts.isEmpty() || !Objects.equals(mounts.getFirst().get("format"),input.format())) throw bad("请选择本站已接入的页面位置和对应广告形式");
        String presetSize=Objects.toString(mounts.getFirst().get("size"),"");
        if(presetSize.isBlank()) throw bad("该页面位置尚未配置预设尺寸");
        if(input.size()!=null && !presetSize.equals(input.size().replace('x','×'))) throw bad("广告位尺寸为页面预设，不可修改");
        db.queryForObject("SELECT version FROM media_position_catalog WHERE id=1 FOR UPDATE",Long.class);
        var existing=db.queryForList("SELECT mount_point FROM media_ad_positions WHERE code=?",code);
        if(!existing.isEmpty() && !input.mountPoint().equals(existing.getFirst().get("mount_point"))) throw bad("已有位置的页面绑定不可修改");
        if(Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM media_ad_positions WHERE mount_point=? AND code<>?)",Boolean.class,input.mountPoint(),code))) throw bad("该页面位置已配置，请编辑现有预留位置");
        db.update("""
            INSERT INTO media_ad_positions(code,name,mount_point,status) VALUES(?,?,?,?)
            ON CONFLICT(code) DO UPDATE SET name=excluded.name,status=excluded.status
            """,code,input.name().trim(),input.mountPoint(),input.status());
        db.update("UPDATE media_position_catalog SET version=version+1 WHERE id=1");
        return reply(Map.of("saved",true));
    }
    @PostMapping("/api/publisher-authorization/positions")
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public ResponseEntity<Map<String,Object>> catalog(@RequestBody Grant grant) {
        var credential=connection.credential();
        boolean permitted=grant!=null && grant.request()!=null && grant.token()!=null && credential!=null && credential.apiKey().equals(grant.apiKey())
            && Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM media_registration_consents c
                JOIN website_administrators a ON a.user_id=c.administrator_id JOIN users u ON u.id=a.user_id
                WHERE c.request_id=? AND c.connection_token=? AND c.positions_allowed AND u.login_enabled)
                """,Boolean.class,grant.request(),grant.token()));
        if(!permitted) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"未获得本站预留广告位置读取授权");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reply(Map.of(
            "version",db.queryForObject("SELECT version FROM media_position_catalog WHERE id=1",Long.class),"positions",rows())));
    }
    private List<Map<String,Object>> rows() {
        return db.queryForList("""
            SELECT p.code AS "positionCode",p.name,p.mount_point AS "mountPoint",m.format,m.size,p.status
            FROM media_ad_positions p JOIN media_position_mounts m ON m.code=p.mount_point ORDER BY p.code
            """);
    }
    private static Map<String,Object> reply(Object data) { return Map.of("code","SUCCESS","data",data); }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
}
