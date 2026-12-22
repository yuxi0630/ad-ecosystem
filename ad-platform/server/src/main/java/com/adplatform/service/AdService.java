package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dto.AdRequests.*;
import com.adplatform.dto.AdminAd;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdService {
    private static final Set<String> EDITABLE_SUBMISSIONS = Set.of("REJECTED", "DRAFT");
    private final AdDao ads;
    private final CredentialDao credentials;
    private final MemberService members;
    private final AccountService accounts;
    private final OperationLogService audit;

    public AdService(AdDao ads, CredentialDao credentials, MemberService members, AccountService accounts,
                     OperationLogService audit) {
        this.ads = ads;
        this.credentials = credentials;
        this.members = members;
        this.accounts = accounts;
        this.audit = audit;
    }

    public List<AdminAd> all() { return ads.adminList(); }
    public List<Ad> own(String username) { return ads.list(advertiser(username).id()); }
    public Ad detail(String username, long id) { return own(advertiser(username), id, false); }

    @Transactional
    public Ad create(String username, Creative input) {
        var member = advertiser(username);
        members.member(member.id(), true);
        var credential = credentials.credential(member.id());
        if (credential == null) throw bad("请先取得站点标识");
        var product = requireProduct(credential.siteId(), input.productId());
        requireNoCurrentAd(credential.siteId(), input.productId(), 0);
        long id = ads.insert(member.id(), credential.siteId(), null, creative(input), product, "DRAFT");
        audit.success("ADS", "CREATE", id);
        return ads.get(id, false);
    }

    @Transactional
    public Ad update(String username, long id, Creative input) {
        var member = advertiser(username);
        members.member(member.id(), true);
        var ad = own(member, id, true);
        if (ad.auditStatus().equals("PENDING")) throw conflict("待审核广告暂不可编辑");
        if (input.productId() != ad.productId()) throw bad("广告关联的商品不可修改");
        if (input.totalBudget().compareTo(ad.spentAmount()) < 0) throw bad("预算不得低于已消耗金额");
        var product = requireProduct(ad.siteId(), ad.productId());
        requireNoCurrentAd(ad.siteId(), ad.productId(), id);
        ads.edit(id, creative(input), product);
        audit.success("ADS", "EDIT", id);
        return ads.get(id, false);
    }

    @Transactional
    public Ad submit(String username, long id) {
        var member = advertiser(username);
        members.member(member.id(), true);
        var ad = own(member, id, true);
        if (!EDITABLE_SUBMISSIONS.contains(ad.auditStatus())) throw conflict("当前广告不可提交审核");
        requireProduct(ad.siteId(), ad.productId());
        requireNoCurrentAd(ad.siteId(), ad.productId(), id);
        ads.auditStatus(id, "PENDING", null);
        audit.success("ADS", "SUBMIT", id);
        return ads.get(id, false);
    }

    @Transactional
    public Ad review(String admin, long id, Review input) {
        var ad = get(id, true);
        if (!ad.auditStatus().equals("PENDING")) throw conflict("广告已处理或尚未提交");
        String reason = input.reason();
        if ("REJECTED".equals(input.result()) && (reason == null || reason.isBlank())) {
            throw bad("请说明驳回原因");
        }
        if ("APPROVED".equals(input.result())) requireProduct(ad.siteId(), ad.productId());
        ads.review(id, accounts.id(admin), input.result(), "REJECTED".equals(input.result()) ? reason.strip() : null);
        audit.success("ADS", "REVIEW_" + input.result(), id);
        return ads.get(id, false);
    }

    @Transactional
    public Ad delivery(String username, long id, String state) {
        var ad = own(advertiser(username), id, true);
        if (!"APPROVED".equals(ad.auditStatus())) throw conflict("广告尚未通过审核");
        if ("ACTIVE".equals(state)) {
            requireProduct(ad.siteId(), ad.productId());
            if (!ad.endTime().isAfter(OffsetDateTime.now())) throw conflict("广告投放时段已结束");
            BigDecimal charge = "CPM".equals(ad.billingType()) ? ad.unitPrice().movePointLeft(3) : ad.unitPrice();
            if (ad.totalBudget().subtract(ad.spentAmount()).compareTo(charge) < 0) throw conflict("剩余预算不足");
        }
        ads.delivery(id, state);
        audit.success("ADS", "DELIVERY_" + state, id);
        return ads.get(id, false);
    }

    @Transactional
    public void catalog(SignedSite site, CatalogProduct input) {
        advertiserSite(site);
        var registered = uri(site.websiteUrl());
        var target = uri(input.targetUrl());
        if (!sameOrigin(registered, target) || !target.getPath().equals("/products/" + input.productId())
                || target.getRawQuery() != null || target.getRawFragment() != null) {
            throw bad("商品链接须属于登记的站点及商品");
        }
        ads.catalog(site.siteId(), new CatalogProduct(input.productId(), input.category().strip(),
            input.tags().stream().map(t -> t.strip().toLowerCase(Locale.ROOT)).distinct().toList(),
            target.toString(), input.promotable(), input.version()));
    }

    @Transactional
    public Ad siteSubmit(SignedSite site, Submission input) {
        advertiserSite(site);
        members.member(site.memberId(), true);
        var existing = ads.submitted(site.siteId(), input.requestId());
        if (existing != null) return existing;
        if (input.product().productId() != input.creative().productId()) throw bad("提交与商品标识不一致");
        requireNoCurrentAd(site.siteId(), input.product().productId(), 0);
        catalog(site, input.product());
        var product = requireProduct(site.siteId(), input.product().productId());
        long id = ads.insert(site.memberId(), site.siteId(), input.requestId(), creative(input.creative()), product, "PENDING");
        audit.siteSuccess(site.memberId(), "ADS", "SITE_SUBMIT", id);
        return ads.get(id, false);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000)
    @Transactional
    public void finishExpired() {
        String trace = UUID.randomUUID().toString();
        for (long id : ads.finishExpired()) audit.systemSuccess("ADS", "DELIVERY_FINISHED", id, trace);
    }

    public Ad siteDetail(SignedSite site, long id) {
        return siteAd(site, id, false);
    }

    @Transactional
    public Ad siteWithdraw(SignedSite site, long id) {
        var ad = siteAd(site, id, true);
        if ("WITHDRAWN".equals(ad.auditStatus())) return ad;
        if (!"PENDING".equals(ad.auditStatus())) throw conflict("只有待审核广告可以撤回");
        ads.auditStatus(id, "WITHDRAWN", null);
        audit.siteSuccess(site.memberId(), "ADS", "SITE_WITHDRAW", id);
        return get(id, false);
    }

    private Ad siteAd(SignedSite site, long id, boolean lock) {
        advertiserSite(site);
        var ad = get(id, lock);
        if (!ad.siteId().equals(site.siteId()) || ad.advertiserId() != site.memberId()) throw missing();
        return ad;
    }

    private void requireNoCurrentAd(UUID site, long product, long exceptId) {
        if (ads.hasCurrentAd(site, product, exceptId)) throw conflict("该商品已有待审核或已创建的广告");
    }

    private Member advertiser(String username) {
        var member = members.own(username);
        if (!"ADVERTISER".equals(member.memberType()) || !"APPROVED".equals(member.reviewStatus())
                || !"ACTIVE".equals(member.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "广告投放商须审核通过并启用");
        }
        return member;
    }

    private static void advertiserSite(SignedSite site) {
        if (!"ADVERTISER".equals(site.memberType())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅投放商站点可以调用");
        }
    }

    private Ad own(Member member, long id, boolean lock) {
        var ad = get(id, lock);
        if (ad.advertiserId() != member.id() || Set.of("WITHDRAWN", "DELETED").contains(ad.auditStatus())) throw missing();
        return ad;
    }

    private Ad get(long id, boolean lock) {
        var ad = ads.get(id, lock);
        if (ad == null) throw missing();
        return ad;
    }

    private CatalogProduct requireProduct(UUID site, long id) {
        var product = ads.product(site, id);
        if (product == null || !product.promotable()) throw conflict("商品未上架或未同步至平台");
        return product;
    }

    private static Creative creative(Creative input) {
        uri(input.imageUrl());
        var start = input.startTime() == null ? OffsetDateTime.now() : input.startTime();
        var end = input.endTime() == null ? start.plusDays(30) : input.endTime();
        if (!end.isAfter(start)) throw bad("结束时间须晚于开始时间");
        return new Creative(input.title().strip(), input.description().strip(), input.imageUrl(), input.productId(),
                            input.billingType(), input.unitPrice(), input.totalBudget(), start, end,
                            input.slotFormat() == null ? "responsive" : input.slotFormat(),
                            input.creativeSize() == null ? null : input.creativeSize().replace('x', '×'));
    }

    private static URI uri(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getHost() != null && uri.getRawUserInfo() == null
                    && Set.of("https", "http").contains(uri.getScheme().toLowerCase(Locale.ROOT))) return uri;
        } catch (IllegalArgumentException ignored) {
            // Invalid URL is reported as a field error.
        }
        throw bad("请使用有效的 HTTP(S) 链接");
    }

    private static boolean sameOrigin(URI a, URI b) {
        return a.getHost().equalsIgnoreCase(b.getHost()) && a.getScheme().equalsIgnoreCase(b.getScheme())
                && port(a) == port(b);
    }

    private static int port(URI uri) {
        return uri.getPort() != -1 ? uri.getPort() : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private static ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "广告不存在或无权操作"); }
}

