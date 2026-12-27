package com.socialmedia.dao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AdReceiptDao extends com.adecosystem.media.dao.AdReceiptDao {
    public AdReceiptDao(JdbcTemplate db) {
        super(db);
    }
}
