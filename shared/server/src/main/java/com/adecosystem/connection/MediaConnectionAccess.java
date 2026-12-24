package com.adecosystem.connection;

import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Administrators are provisioned out of band; public registration cannot grant this permission. */
public class MediaConnectionAccess {
    private final JdbcTemplate db;
    public MediaConnectionAccess(JdbcTemplate db) { this.db = db; }

    public void requireAdministrator(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录媒体网站管理员账号");
        if (!isAdministrator(principal)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅媒体网站管理员可以管理广告平台连接");
    }

    public boolean isAdministrator(Principal principal) {
        if (principal == null) return false;
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM website_administrators a JOIN users u ON u.id=a.user_id
            WHERE u.username=? AND u.login_enabled)
            """, Boolean.class, principal.getName()));
    }
}
