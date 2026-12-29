package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dto.ProductRequests.*;
import com.adplatform.model.*;
import java.net.URI;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductCatalogService {
    private final ProductCatalogDao products;
    private final AdDao ads;
    private final CredentialDao credentials;
    private final MemberService members;
    private final OperationLogService audit;
    public ProductCatalogService(ProductCatalogDao products, AdDao ads, CredentialDao credentials,
                                 MemberService members, OperationLogService audit) {
        this.products = products;
        this.ads = ads;
        this.credentials = credentials;
        this.members = members;
        this.audit = audit;
    }

    public List<ProductListing> products(String username) {
        return products.products(site(advertiser(username)));
    }

    @Transactional
    public void bindProduct(String username, long productId) {
        var member = advertiser(username);
        members.member(member.id(), true);
        UUID site = site(member);
        requireProduct(site, productId);
        ensureBound(site, productId);
    }

    public UUID site(Member member) {
        var credential = credentials.credential(member.id());
        if (credential == null || !"ACTIVE".equals(credential.status())) throw conflict("请先启用商城站点凭证");
        return credential.siteId();
    }

    public void ensureBound(UUID site, long productId) {
        if (!products.bound(site, productId)) {
            products.bind(site, productId);
            audit.success("PRODUCTS", "BIND", productId);
        }
    }

    @Transactional
    public void catalog(SignedSite site, CatalogProduct input) {
        if (!"ADVERTISER".equals(site.memberType())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅投放商站点可以调用");
        }
        var registered = uri(site.websiteUrl());
        var target = uri(input.targetUrl());
        if (!sameOrigin(registered, target) || !target.getPath().equals("/products/" + input.productId())
                || target.getRawQuery() != null || target.getRawFragment() != null) {
            throw bad("商品链接须属于登记的站点及商品");
        }
        products.catalog(site.siteId(), new CatalogProduct(input.productId(), input.category().strip(),
            input.tags().stream().map(t -> t.strip().toLowerCase(Locale.ROOT)).distinct().toList(),
            target.toString(), input.promotable() && !input.deleted(), input.version(), input.name(), input.description(),
            input.imageUrl(), input.deleted()));
        ads.pauseUnavailableProduct(site.siteId(), input.productId());
    }

    public Member advertiser(String username) {
        var member = members.own(username);
        if (!"ADVERTISER".equals(member.memberType()) || !"APPROVED".equals(member.reviewStatus())
                || !"ACTIVE".equals(member.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "广告投放商须审核通过并启用");
        }
        return member;
    }

    public CatalogProduct requireProduct(UUID site, long id) {
        var product = products.product(site, id);
        if (product == null || !product.promotable()) throw conflict("商品未上架或未同步至平台");
        return product;
    }

    public CatalogProduct requireBoundProduct(UUID site, long id) {
        var product = requireProduct(site, id);
        if (!products.bound(site, id)) throw conflict("广告商品关联异常，请刷新后重试");
        return product;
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
}
