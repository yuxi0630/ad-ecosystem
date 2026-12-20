package com.ecommerce.dao;

import com.ecommerce.model.ShopUser;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class UserDao {
    public record LoginAccount(ShopUser user, String passwordHash, boolean loginEnabled) {}

    private final JdbcTemplate db;

    public UserDao(JdbcTemplate db) {
        this.db = db;
    }

    public LoginAccount find(String username) {
        return db.query("""
            SELECT id, username, role, nickname, password_hash, login_enabled FROM users WHERE username = ?
            """, (rs, i) -> new LoginAccount(new ShopUser(rs.getLong("id"), rs.getString("username"),
                    rs.getString("role"), rs.getString("nickname")), rs.getString("password_hash"),
                    rs.getBoolean("login_enabled")), username)
            .stream().findFirst().orElse(null);
    }

    public long insert(String username, String passwordHash, String role) {
        return db.queryForObject("""
            INSERT INTO users(username, password_hash, nickname, role) VALUES (?, ?, ?, ?) RETURNING id
            """, Long.class, username, passwordHash, username, role);
    }

    public void addMerchant(long userId) {
        db.update("INSERT INTO merchants(user_id) VALUES (?)", userId);
    }

    public void updateNickname(long userId, String nickname) {
        db.update("UPDATE users SET nickname = ? WHERE id = ?", nickname, userId);
    }
}

