package com.adplatform.service;

import com.adplatform.model.AdPosition;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
@org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
public class MediaPositionService {
    private final JdbcTemplate db;
    private final PublisherRegistrationService registration;
    private final CredentialIssuer issuer;
    private final ObjectMapper mapper;
    private final TransactionTemplate transaction;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    public MediaPositionService(JdbcTemplate db,PublisherRegistrationService registration,CredentialIssuer issuer,ObjectMapper mapper,PlatformTransactionManager manager) {
        this.db=db;this.registration=registration;this.issuer=issuer;this.mapper=mapper;this.transaction=new TransactionTemplate(manager);
    }
    public List<AdPosition> positions(UUID site) {
        refresh(site);
        return db.query("SELECT code,name,format,size,mount_point,status FROM media_reserved_positions WHERE site_id=? ORDER BY code",
            (rs,row)->new AdPosition(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)),site);
    }
    public void refresh(UUID site) {
        try {
            var grants=db.queryForList("""
                SELECT r.request_id,r.origin,r.token_ciphertext,c.api_key FROM site_credentials c
                JOIN members m ON m.id=c.member_id JOIN accounts a ON a.id=m.account_id
                JOIN publisher_registration_consents r ON r.member_id=m.id
                JOIN publisher_connections p ON p.member_id=m.id AND p.api_key=c.api_key
                WHERE c.site_id=? AND c.status='ACTIVE' AND a.role='PUBLISHER' AND m.status='ACTIVE'
                AND m.review_status='APPROVED' AND a.status='ACTIVE' AND r.positions_allowed AND r.token_ciphertext IS NOT NULL
                """,site);
            if(grants.isEmpty()) throw new IllegalStateException("No current grant");
            var grant=grants.getFirst();
            var endpoint=registration.siteApi(grant.get("origin").toString()).resolve("/api/publisher-authorization/positions");
            if(!"https".equalsIgnoreCase(endpoint.getScheme()) && !("http".equalsIgnoreCase(endpoint.getScheme()) && Set.of("localhost","127.0.0.1","[::1]").contains(endpoint.getHost()))) throw new IllegalStateException("Untrusted transport");
            var body=Map.of("request",grant.get("request_id"),"apiKey",grant.get("api_key"),
                "token",new String(issuer.decrypt(grant.get("token_ciphertext").toString()),StandardCharsets.UTF_8));
            var call=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5)).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body))).build();
            byte[] bytes;
            var response=http.send(call,HttpResponse.BodyHandlers.ofInputStream());
            try(var stream=response.body()) { bytes=stream.readNBytes(262145); }
            if(response.statusCode()!=200 || bytes.length>262144) throw new IllegalStateException("Catalog unavailable");
            var reply=mapper.readTree(bytes);
            var data=reply.path("data");
            if(!"SUCCESS".equals(reply.path("code").asText()) || !data.path("positions").isArray() || data.path("positions").size()>100 || !data.path("version").isIntegralNumber() || data.path("version").asLong()<1) throw new IllegalStateException("Invalid catalog");
            var positions=new ArrayList<AdPosition>();
            var codes=new HashSet<String>(); var mounts=new HashSet<String>();
            for(var item:data.path("positions")) {
                var p=new AdPosition(item.path("positionCode").asText(),item.path("name").asText(),item.path("format").asText(),item.path("size").asText(),item.path("mountPoint").asText(),item.path("status").asText());
                if(!valid(p) || !codes.add(p.positionCode()) || !mounts.add(p.mountPoint())) throw new IllegalStateException("Invalid position");
                positions.add(p);
            }
            long version=data.path("version").asLong();
            transaction.executeWithoutResult(status -> {
                var keys=db.queryForList("SELECT api_key FROM site_credentials WHERE site_id=? AND status='ACTIVE' FOR UPDATE",String.class,site);
                if(keys.isEmpty() || !keys.getFirst().equals(grant.get("api_key"))) throw new IllegalStateException("Credential changed");
                var previous=db.queryForList("SELECT version,api_key FROM media_position_snapshots WHERE site_id=?",site);
                if(!previous.isEmpty() && Objects.equals(previous.getFirst().get("api_key"),grant.get("api_key")) && ((Number)previous.getFirst().get("version")).longValue()>version) return;
                db.update("UPDATE media_reserved_positions SET status='DISABLED' WHERE site_id=?",site);
                for(var p:positions) db.update("""
                    INSERT INTO media_reserved_positions(site_id,code,name,format,size,mount_point,status) VALUES(?,?,?,?,?,?,?)
                    ON CONFLICT(site_id,code) DO UPDATE SET name=excluded.name,format=excluded.format,size=excluded.size,mount_point=excluded.mount_point,status=excluded.status
                    """,site,p.positionCode(),p.name(),p.format(),p.size(),p.mountPoint(),p.status());
                db.update("""
                    UPDATE ad_slots s SET format=p.format,size=p.size FROM media_reserved_positions p
                    WHERE s.site_id=p.site_id AND s.code=p.code AND s.site_id=? AND s.deleted_at IS NULL
                    """,site);
                db.update("""
                    INSERT INTO media_position_snapshots(site_id,api_key,version) VALUES(?,?,?)
                    ON CONFLICT(site_id) DO UPDATE SET api_key=excluded.api_key,version=excluded.version,synced_at=now()
                    """,site,grant.get("api_key"),version);
            });
        } catch(Exception error) {
            if(error instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"无法读取媒体预留位置，请确认媒体服务在线且已授权",error);
        }
    }
    static boolean valid(AdPosition p) {
        return p.positionCode().matches("[a-z][a-z0-9-]{0,63}") && !p.name().isBlank() && p.name().length()<=100
            && p.mountPoint().matches("[a-z][a-z0-9-]{0,63}") && Set.of("横幅","侧边栏","信息流").contains(p.format())
            && p.size().matches("[1-9][0-9]{1,3}×[1-9][0-9]{1,3}") && Set.of("ACTIVE","DISABLED").contains(p.status());
    }
    public Object configuration(UUID site) {
        refresh(site);
        return db.queryForList("""
            SELECT s.id AS \"adSlotId\",p.code AS \"positionCode\",p.mount_point AS \"mountPoint\",p.name,p.format,p.size
            FROM ad_slots s JOIN media_reserved_positions p ON p.site_id=s.site_id AND p.code=s.code
            WHERE s.site_id=? AND s.deleted_at IS NULL AND s.status='ACTIVE' AND p.status='ACTIVE' ORDER BY s.id
            """,site);
    }
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=60000,initialDelay=15000)
    public void synchronize() {
        for(UUID site:db.queryForList("""
            SELECT c.site_id FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id
            JOIN publisher_connections p ON p.member_id=m.id AND p.api_key=c.api_key
            WHERE c.status='ACTIVE' AND a.role='PUBLISHER' AND m.status='ACTIVE' AND m.review_status='APPROVED'
            """,UUID.class)) {
            try { refresh(site); }
            catch(ResponseStatusException error) { org.slf4j.LoggerFactory.getLogger(getClass()).warn("Media positions sync deferred site={}",site); }
        }
    }
}
