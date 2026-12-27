package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dao.ReportingDao.Scope;
import com.adplatform.model.ReportingFilter;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReportingService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Logger LOG = LoggerFactory.getLogger(ReportingService.class);
    private final ReportingDao dao;
    private final FinanceDao finance;
    private final CredentialDao credentials;
    private final MemberService members;
    public ReportingService(ReportingDao dao,CredentialDao credentials,MemberService members,FinanceDao finance) {
        this.dao = dao;
        this.credentials = credentials;
        this.members = members;
        this.finance = finance;
    }

    public List<Map<String,Object>> statistics(Authentication user,ReportingFilter filter,boolean daily) {
        return dao.statistics(scope(user), dates(filter), daily);
    }

    public List<Map<String,Object>> charges(Authentication user, ReportingFilter filter) {
        return dao.charges(scope(user), dates(filter));
    }

    private ReportingFilter dates(ReportingFilter filter) {
        LocalDate to = filter.to() == null ? LocalDate.now(ZONE) : filter.to();
        LocalDate from = filter.from() == null ? to.minusDays(29) : filter.from();
        if (from.isAfter(to) || from.plusYears(1).isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"查询日期范围无效");
        }
        return new ReportingFilter(from,to,filter.ad(),filter.media(),filter.slot(),filter.advertiser());
    }

    public Map<String,Object> options(Authentication user) { return dao.options(scope(user)); }

    public Map<String,Object> records(Authentication user, ReportingFilter filter, String result, int page, int size) {
        pagination(page,size);
        if (result != null && !Set.of("CHARGED","SKIPPED_BUDGET").contains(result)) throw bad("扣费状态无效");
        return finance.records(scope(user),dates(filter),result,page,size);
    }

    public Map<String,Object> statements(Authentication user, ReportingFilter filter, String kind, Long member, int page, int size) {
        pagination(page,size);
        if (kind == null || !Set.of("ADVERTISER","PUBLISHER").contains(kind)) throw bad("账单类型无效");
        return finance.statements(scope(user),dates(filter),kind,member,page,size);
    }

    public Map<String,Object> statementRecords(Authentication user, long id, int page, int size) {
        pagination(page,size);
        var statement = finance.statement(scope(user),id);
        if (statement == null || statement.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"账单不存在或无权查看");
        if ("PUBLISHER".equals(statement.get("kind")) && statement.get("siteId") == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"媒体账单缺少站点关联");
        LocalDate date = LocalDate.parse(statement.get("period").toString());
        var statementScope = "PUBLISHER".equals(statement.get("kind"))
            ? new Scope(null,(UUID)statement.get("siteId"),true,false)
            : new Scope(((Number)statement.get("memberId")).longValue(),null,false,false);
        return finance.records(statementScope,new ReportingFilter(date,date,null,null,null),"CHARGED",page,size);
    }

    private void pagination(int page,int size) {
        if (page < 1 || page > 1000000 || size < 1 || size > 50) throw bad("分页参数无效");
    }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }

    public List<Map<String,Object>> settlements(Authentication user) { return dao.settlements(scope(user)); }

    @Scheduled(cron = "0 10 0 * * *",zone = "Asia/Shanghai")
    @Transactional
    public int closeDays() {
        int changes = dao.settle(LocalDate.now(ZONE));
        LOG.info("daily settlement updated={}",changes);
        return changes;
    }

    private Scope scope(Authentication user) {
        if (user.getAuthorities().stream().anyMatch(role -> role.getAuthority().equals("ROLE_ADMIN"))) {
            return new Scope(null,null,false,true);
        }
        var member = members.own(user.getName());
        if (member.memberType().equals("ADVERTISER")) return new Scope(member.id(),null,false,false);
        var credential = credentials.credential(member.id());
        if (credential == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"媒体尚无站点标识");
        return new Scope(null,credential.siteId(),true,false);
    }
}

