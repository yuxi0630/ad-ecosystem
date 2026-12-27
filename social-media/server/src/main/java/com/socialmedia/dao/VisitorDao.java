package com.socialmedia.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VisitorDao extends com.adecosystem.media.dao.VisitorDao {
    public VisitorDao(JdbcTemplate db) {
        super(db);
    }
}
