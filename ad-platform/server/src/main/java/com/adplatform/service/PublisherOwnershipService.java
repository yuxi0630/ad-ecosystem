package com.adplatform.service;

import com.adplatform.model.Member;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PublisherOwnershipService {
    private final JdbcTemplate db;
    public PublisherOwnershipService(JdbcTemplate db) { this.db = db; }

    public static String origin(String url) {
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme().toLowerCase(java.util.Locale.ROOT);
            String host = uri.getHost();
            if (host == null || uri.getUserInfo() != null || !(scheme.equals("http") || scheme.equals("https"))) throw new IllegalArgumentException();
            int port = uri.getPort();
            if ((scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443)) port = -1;
            return new URI(scheme, null, host.toLowerCase(java.util.Locale.ROOT), port, null, null, null).toString();
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "网站地址无效");
        }
    }

    public void requireOwner(Member member) {
        if (!"PUBLISHER".equals(member.memberType())) return;
        boolean verified = Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM publisher_site_owners WHERE origin=? AND member_id=?)
            """, Boolean.class, origin(member.websiteUrl()), member.id()));
        if (!verified) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请先由管理员核验并绑定网站管理权");
    }

    public boolean connected(long memberId) {
        return db.query("""
            SELECT o.origin,m.website_url FROM publisher_connections p JOIN site_credentials c ON c.member_id=p.member_id
            JOIN members m ON m.id=c.member_id JOIN accounts a ON a.id=m.account_id
            JOIN publisher_site_owners o ON o.member_id=m.id
            WHERE p.member_id=? AND p.api_key=c.api_key AND c.status='ACTIVE'
            AND m.review_status='APPROVED' AND m.status='ACTIVE' AND a.status='ACTIVE'
            """, (rs, row) -> rs.getString(1).equals(origin(rs.getString(2))), memberId).stream().anyMatch(Boolean.TRUE::equals);
    }

    public void requireConnected(UUID site) {
        var rows = db.query("SELECT member_id FROM site_credentials WHERE site_id=?", (rs, row) -> rs.getLong(1), site);
        if (rows.isEmpty() || !connected(rows.getFirst())) {
            if (!rows.isEmpty() && Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM publisher_registration_consents WHERE member_id=?)",Boolean.class,rows.getFirst()))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "凭证正在自动连接，请稍后重试");
            }
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请先连接广告平台");
        }
    }
}
