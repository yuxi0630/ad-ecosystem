package com.adplatform.dao;

import com.adplatform.model.OperationLog;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class OperationLogDao {
    private static final String SELECT = """
        SELECT l.*, a.username AS operator FROM operation_logs l
        LEFT JOIN accounts a ON a.id = l.operator_id
        """;
    private static final RowMapper<OperationLog> ROW = (rs, row) -> new OperationLog(
        rs.getLong("id"), rs.getObject("operator_id", Long.class), rs.getString("operator"),
        rs.getString("operator_role"), rs.getString("module"), rs.getString("action"),
        rs.getString("target_id"), rs.getString("description"), rs.getString("result"),
        rs.getString("trace_id"), rs.getObject("created_at", OffsetDateTime.class)
    );
    private final NamedParameterJdbcTemplate db;

    public OperationLogDao(NamedParameterJdbcTemplate db) {
        this.db = db;
    }

    public void insert(long operator, String role, String module, String action, String target, String trace) {
        db.update("""
            INSERT INTO operation_logs(operator_id, operator_role, module, action, target_id, result, trace_id)
            VALUES (:operator, :role, :module, :action, :target, 'SUCCESS', :trace)
            """, Map.of("operator", operator, "role", role, "module", module, "action", action,
                        "target", target, "trace", trace));
    }

    public void system(String module, String action, String target, String trace) {
        db.update("""
            INSERT INTO operation_logs(operator_role,module,action,target_id,result,trace_id)
            VALUES ('SYSTEM',:module,:action,:target,'SUCCESS',:trace)
            """, Map.of("module",module,"action",action,"target",target,"trace",trace));
    }

    public OperationLog find(long id) {
        return db.query(SELECT + " WHERE l.id = :id", Map.of("id", id), ROW)
            .stream().findFirst().orElse(null);
    }

    public Map<String, Object> list(Map<String, Object> filters, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE TRUE");
        for (String key : filters.keySet()) {
            where.append(switch (key) {
                case "operatorId" -> " AND l.operator_id = :operatorId";
                case "module" -> " AND l.module = :module";
                case "action" -> " AND l.action = :action";
                case "result" -> " AND l.result = :result";
                case "traceId" -> " AND l.trace_id = :traceId";
                case "startTime" -> " AND l.created_at >= :startTime";
                case "endTime" -> " AND l.created_at <= :endTime";
                default -> throw new IllegalArgumentException("Unknown audit filter");
            });
        }
        Long total = db.queryForObject("SELECT count(*) FROM operation_logs l" + where, filters, Long.class);
        var args = new HashMap<>(filters);
        args.put("size", size);
        args.put("offset", (page - 1L) * size);
        var items = db.query(SELECT + where + " ORDER BY l.created_at DESC, l.id DESC LIMIT :size OFFSET :offset",
                             args, ROW);
        return Map.of("items", items, "total", total, "page", page, "size", size);
    }
}

