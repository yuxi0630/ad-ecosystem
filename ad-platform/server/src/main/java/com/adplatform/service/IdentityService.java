package com.adplatform.service;

import com.adplatform.dao.IdentityDao;
import com.adplatform.model.SignedSite;
import java.net.URI;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class IdentityService {
    private static final Logger LOG = LoggerFactory.getLogger(IdentityService.class);
    private final IdentityDao dao;
    private InterestService interests;
    @org.springframework.beans.factory.annotation.Autowired
    public void setInterests(InterestService interests) {this.interests=interests;}
    public IdentityService(IdentityDao dao) { this.dao = dao; }

    @Transactional
    public UUID start(SignedSite site, UUID localVisitor, UUID state) {
        return start(site,localVisitor,state,false);
    }

    @Transactional
    public UUID start(SignedSite site, UUID localVisitor, UUID state,boolean freshIdentity) {
        if (!dao.lockConsented(site.siteId(), localVisitor)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请先允许个性化广告");
        }
        URI origin = siteUri(site.websiteUrl());
        UUID id = UUID.randomUUID();
        dao.start(new IdentityDao.SyncTicket(id, site.siteId(), localVisitor, state,
            origin.resolve("/api/identity/callback").toString(),freshIdentity));
        return id;
    }

    private static URI siteUri(String website) {
        URI origin = URI.create(website);
        if (origin.getHost() == null || origin.getUserInfo() != null
                || !("https".equalsIgnoreCase(origin.getScheme()) || "http".equalsIgnoreCase(origin.getScheme()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "站点地址未登记");
        }
        return origin;
    }

    public record SyncRedirect(UUID visitor, URI callback) {}

    @Transactional
    public SyncRedirect browser(UUID ticket, UUID cookie) {
        if(cookie!=null) dao.lockAuthorized(cookie);
        UUID previous=dao.canonical(cookie);
        UUID mapped=dao.canonical(dao.ticketVisitor(ticket));
        UUID visitor=previous==null?mapped:previous;
        if (!dao.hasVisitor(visitor)) {
            visitor = UUID.randomUUID();
            dao.createVisitor(visitor);
        }
        UUID code = UUID.randomUUID();
        var redirect = dao.bindBrowser(ticket, visitor, code);
        if (redirect == null) {
            LOG.warn("cookie synchronization result=rejected");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "同步凭证无效或已过期");
        }
        // Only a valid browser-mediated ticket may reconcile this browser's epochs.
        if(dao.rotate(mapped,visitor) && interests!=null) interests.reconcileBrowser(mapped,visitor);
        return new SyncRedirect(visitor,
            URI.create(redirect.callback() + "?code=" + code + "&state=" + redirect.state()));
    }

    @Transactional
    public void claim(SignedSite site, UUID visitor, UUID state, UUID code) {
        if (!dao.lockConsented(site.siteId(), visitor)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "个性化授权已撤回");
        }
        UUID platformVisitor = dao.consume(site.siteId(), code, state, visitor);
        if (platformVisitor == null || !dao.lockAuthorized(platformVisitor)) {
            LOG.warn("cookie synchronization claim=rejected site={}", site.siteId());
            throw new ResponseStatusException(HttpStatus.CONFLICT, "无法完成访客同步");
        }
        dao.associate(site.siteId(), visitor, platformVisitor);
        LOG.info("cookie synchronization result=success site={}", site.siteId());
    }

    @Transactional
    public void revoke(SignedSite site, UUID visitor) {
        dao.denyConsent(site.siteId(), visitor);
        dao.revoke(site.siteId(), visitor);
        LOG.info("visitor consent result=withdrawn site={}", site.siteId());
    }

    @Transactional
    public void consent(SignedSite site, UUID visitor, boolean allowed, long version, UUID account) {
        if (!dao.consent(site.siteId(), visitor, allowed, version)) return;
        if (!allowed) {
            dao.revoke(site.siteId(), visitor);
            if (account != null && "ADVERTISER".equals(site.memberType())) {
                dao.clearAccount(AccountContactService.accountProfile(site, account));
            }
        }
        LOG.info("visitor consent allowed={} site={} version={}", allowed, site.siteId(), version);
    }

    @Transactional
    public boolean synced(SignedSite site, UUID visitor) {
        return dao.lockConsented(site.siteId(), visitor) && dao.resolve(site.siteId(), visitor) != null;
    }
}

