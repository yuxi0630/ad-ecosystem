package com.adplatform.service;

import com.adplatform.dao.AccountDao;
import com.adplatform.dao.OperationLogDao;
import com.adplatform.model.OperationLog;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OperationLogService {
    private final OperationLogDao logs;
    private final AccountDao accounts;
    private final com.adplatform.dao.MemberDao members;

    public OperationLogService(OperationLogDao logs, AccountDao accounts, com.adplatform.dao.MemberDao members) {
        this.logs = logs;
        this.accounts = accounts;
        this.members = members;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void success(String module, String action, long target) {
        targetSuccess(module, action, Long.toString(target));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void targetSuccess(String module, String action, String target) {
        var principal = SecurityContextHolder.getContext().getAuthentication();
        var account = accounts.account(principal.getName());
        String trace = MDC.get("traceId");
        logs.insert(account.id(), account.role(), module, action, target,
                    trace == null ? UUID.randomUUID().toString() : trace);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void siteSuccess(long memberId, String module, String action, long target) {
        var member = members.member(memberId, false);
        logs.insert(member.accountId(), member.memberType(), module, action, Long.toString(target), MDC.get("traceId"));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void systemSuccess(String module, String action, long target, String trace) {
        logs.system(module, action, Long.toString(target), trace);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> list(Long operatorId, String module, String action, String result,
                                    String traceId, OffsetDateTime start, OffsetDateTime end, int page, int size) {
        if (page < 1 || size < 1 || size > 100 || (start != null && end != null && end.isBefore(start))
                || (operatorId != null && operatorId <= 0)
                || (result != null && !Set.of("SUCCESS", "FAILURE").contains(result))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "审计筛选参数无效");
        }
        Map<String, Object> filters = new HashMap<>();
        put(filters, "operatorId", operatorId);
        put(filters, "module", module);
        put(filters, "action", action);
        put(filters, "result", result);
        put(filters, "traceId", traceId);
        put(filters, "startTime", start);
        put(filters, "endTime", end);
        return logs.list(filters, page, size);
    }

    public OperationLog detail(long id) {
        var record = logs.find(id);
        if (record == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "操作记录不存在");
        return record;
    }

    private static void put(Map<String, Object> filters, String key, Object value) {
        if (value instanceof String text && text.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "筛选参数过长");
        }
        if (value != null) filters.put(key, value);
    }
}

