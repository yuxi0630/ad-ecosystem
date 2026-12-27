package com.adplatform.service;

import com.adplatform.model.Member;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SiteConnectionService {
    private static final String CALLBACK_PATH = "/api/merchant/ad-platform/callback";
    private static final String MEDIA_CALLBACK_PATH = "/api/ad-platform/callback";
    private final JdbcTemplate db;
    private final MemberService members;
    private final CredentialIssuer issuer;
    private final OperationLogService audit;
    private final PublisherOwnershipService ownership;

    public SiteConnectionService(JdbcTemplate db, MemberService members, CredentialIssuer issuer,
                                 OperationLogService audit, PublisherOwnershipService ownership) {
        this.db = db;
        this.members = members;
        this.issuer = issuer;
        this.audit = audit;
        this.ownership = ownership;
    }

    public Map<String, String> preview(String username, String callback) {
        var member = eligibleMember(username, callback);
        return Map.of("websiteName", member.websiteName(), "websiteUrl", member.websiteUrl());
    }

    public Map<String, String> productConnection(String username) {
        var member = members.own(username);
        if (!"ADVERTISER".equals(member.memberType()) || !"APPROVED".equals(member.reviewStatus())
                || !"ACTIVE".equals(member.status())) throw reject("请先完成商家入驻审核并启用账号");
        var states = db.query("""
            SELECT c.status,
              EXISTS(SELECT 1 FROM publisher_connections p WHERE p.member_id=m.id AND p.api_key=c.api_key) AS connected,
              EXISTS(SELECT 1 FROM publisher_registration_consents r WHERE r.member_id=m.id AND r.origin=?) AS consent
            FROM members m LEFT JOIN site_credentials c ON c.member_id=m.id WHERE m.id=?
            """, (rs, row) -> {
                String credential = rs.getString("status");
                if (credential != null && !"ACTIVE".equals(credential)) return "CREDENTIAL_DISABLED";
                if (rs.getBoolean("connected")) return "CONNECTED";
                return rs.getBoolean("consent") ? "SYNCING" : "RECONNECT_REQUIRED";
            }, PublisherOwnershipService.origin(member.websiteUrl()), member.id());
        return Map.of("state", states.getFirst(), "authorizationUrl",
            URI.create(member.websiteUrl()).resolve("/sync-products").toString());
    }

    @Transactional
    public String authorize(String username, String callback, String state, String challenge) {
        var member = eligibleMember(username, callback);
        var code = UUID.randomUUID();
        int issued = db.update("""
            INSERT INTO merchant_connection_codes (code,member_id,api_key,callback,challenge,expires_at)
            SELECT ?,m.id,c.api_key,?,?,now() + interval '2 minutes'
            FROM site_credentials c
            JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id
            WHERE m.id=? AND m.review_status='APPROVED'
              AND m.status='ACTIVE' AND a.status='ACTIVE' AND c.status='ACTIVE'
            """, code, callback, challenge, member.id());
        if (issued != 1) throw reject("请先启用该网站的站点凭证");
        audit.success("CREDENTIALS", "AUTHORIZE_CONNECTION", member.id());
        return callback + "?code=" + code + "&state=" + state;
    }

    @Transactional
    public Map<String, String> exchange(UUID code, String callback, String verifier) {
        var result = db.query("""
            DELETE FROM merchant_connection_codes g
            USING site_credentials c, members m, accounts a
            WHERE g.code=? AND g.callback=? AND g.challenge=? AND g.expires_at>now()
              AND m.id=g.member_id AND a.id=m.account_id AND c.member_id=m.id
              AND m.review_status='APPROVED' AND m.status='ACTIVE'
              AND a.status='ACTIVE' AND c.status='ACTIVE' AND c.api_key=g.api_key
            RETURNING c.api_key,c.secret_ciphertext
            """, (rs, row) -> Map.entry(rs.getString("api_key"), rs.getString("secret_ciphertext")),
            code, callback, challenge(verifier));
        if (result.isEmpty()) throw reject("授权码无效或已过期，请重新连接");
        var credential = result.getFirst();
        var owner = db.query("SELECT member_id FROM site_credentials WHERE api_key=?", (rs, row) -> rs.getLong(1), credential.getKey());
        var member = members.member(owner.getFirst(), true);
        ownership.requireOwner(member);
        String callbackPath = "PUBLISHER".equals(member.memberType()) ? MEDIA_CALLBACK_PATH : CALLBACK_PATH;
        if (!URI.create(member.websiteUrl()).resolve(callbackPath).toString().equals(callback)) {
            throw reject("网站资料已变更，请重新发起连接");
        }
        db.update("""
            INSERT INTO publisher_connections(member_id,api_key) VALUES (?,?)
            ON CONFLICT(member_id) DO UPDATE SET api_key=excluded.api_key,connected_at=now()
            """, member.id(), credential.getKey());
        try {
            return Map.of("apiKey", credential.getKey(), "apiSecret",
                new String(issuer.decrypt(credential.getValue()), StandardCharsets.UTF_8));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "暂时无法读取网站接口凭证");
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void removeExpired() {
        db.update("DELETE FROM merchant_connection_codes WHERE expires_at <= now()");
    }

    private Member eligibleMember(String username, String callback) {
        var member = members.own(username);
        ownership.requireOwner(member);
        String path = switch (member.memberType()) {
            case "ADVERTISER" -> CALLBACK_PATH;
            case "PUBLISHER" -> MEDIA_CALLBACK_PATH;
            default -> throw reject("当前账号无法授权网站接入");
        };
        if (!"APPROVED".equals(member.reviewStatus()) || !"ACTIVE".equals(member.status())) {
            throw reject("请登录已审核并启用的网站会员账号");
        }
        URI site = URI.create(member.websiteUrl());
        if (site.getHost() == null || site.getUserInfo() != null
                || !("http".equalsIgnoreCase(site.getScheme()) || "https".equalsIgnoreCase(site.getScheme()))
                || !site.resolve(path).toString().equals(callback)) {
            throw reject("当前会员登记的网站地址或合作身份与发起连接的网站不一致");
        }
        return member;
    }

    private static String challenge(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static ResponseStatusException reject(String reason) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, reason);
    }
}
