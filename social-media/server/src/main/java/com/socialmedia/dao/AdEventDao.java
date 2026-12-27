package com.socialmedia.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdEventDao extends com.adecosystem.media.dao.AdEventDao {
    public AdEventDao(JdbcTemplate db) {
        super(db);
    }
}
