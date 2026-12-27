package com.adplatform.controller;

import com.adplatform.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Server-to-server credential delivery under the administrator's persisted registration consent. */
@RestController
@RequestMapping("/api/site/registration-connection")
public class RegistrationConnectionController {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final CredentialIssuer issuer;
    private final MemberService members;
    private final PublisherOwnershipService ownership;
    private CredentialPushService pushes;
    @org.springframework.beans.factory.annotation.Autowired
    void setPushes(CredentialPushService pushes) { this.pushes = pushes; }
    public RegistrationConnectionController(JdbcTemplate db,PasswordEncoder encoder,CredentialIssuer issuer,MemberService members,PublisherOwnershipService ownership) {
        this.db=db;this.encoder=encoder;this.issuer=issuer;this.members=members;this.ownership=ownership;
    }
    public record Delivery(@NotNull UUID request,@NotBlank @Size(max=100) String token,@Size(max=100) String apiKey) {}

    @PostMapping("/enable-push")
    @Transactional
    public void enablePush(@Valid @RequestBody Delivery input) {
        long member = member(input);
        db.update("UPDATE publisher_registration_consents SET token_ciphertext=? WHERE member_id=?", issuer.encrypt(input.token()), member);
        pushes.enqueue(member);
    }
    private long member(Delivery input) {
        var rows=db.query("SELECT member_id,token_hash,origin FROM publisher_registration_consents WHERE request_id=?",
            (rs,row)->new Consent(rs.getLong(1),rs.getString(2),rs.getString(3)),input.request());
        if(rows.isEmpty() || !encoder.matches(input.token(),rows.getFirst().hash())) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"注册授权不存在或已撤销");
        var consent=rows.getFirst();
        var member=members.member(consent.member(),false);
        if(!consent.origin().equals(PublisherOwnershipService.origin(member.websiteUrl()))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"网站资料已变更");
        ownership.requireOwner(member);
        return member.id();
    }
    @PostMapping("/read")
    public ResponseEntity<?> read(@Valid @RequestBody Delivery input) {
        long member=member(input);
        var rows=db.query("""
            SELECT c.api_key,c.secret_ciphertext FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id WHERE m.id=? AND m.review_status='APPROVED'
            AND m.status='ACTIVE' AND a.status='ACTIVE' AND c.status='ACTIVE'
            """,(rs,row)->Map.entry(rs.getString(1),rs.getString(2)),member);
        if(rows.isEmpty()) return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
        try {
            var credential=rows.getFirst();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("apiKey",credential.getKey(),"apiSecret",new String(issuer.decrypt(credential.getValue()),StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException error) {throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"暂时无法读取凭证");}
    }
    @PostMapping("/ack")
    @Transactional
    public void acknowledge(@Valid @RequestBody Delivery input) {
        long member=member(input);
        int saved=db.update("""
            INSERT INTO publisher_connections(member_id,api_key)
            SELECT c.member_id,c.api_key FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id WHERE c.member_id=? AND c.api_key=? AND c.status='ACTIVE'
            AND m.review_status='APPROVED' AND m.status='ACTIVE' AND a.status='ACTIVE'
            ON CONFLICT(member_id) DO UPDATE SET api_key=excluded.api_key,connected_at=now()
            """,member,input.apiKey());
        if(saved!=1) throw new ResponseStatusException(HttpStatus.CONFLICT,"凭证已变更");
    }
    private record Consent(long member,String hash,String origin) {}
}
