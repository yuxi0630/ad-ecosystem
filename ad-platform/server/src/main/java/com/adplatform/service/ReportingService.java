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
    private final CredentialDao credentials;
    private final MemberService members;
    public ReportingService(ReportingDao dao,CredentialDao credentials,MemberService members) {
        this.dao = dao;
        this.credentials = credentials;
        this.members = members;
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
        return new ReportingFilter(from,to,filter.ad(),filter.media(),filter.slot());
    }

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

