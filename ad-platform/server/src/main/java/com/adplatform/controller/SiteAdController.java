package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.dto.AdRequests.*;
import com.adplatform.model.SignedSite;
import com.adplatform.service.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/site")
public class SiteAdController {
    private final SiteAuthentication auth;
    private final SiteRequest requests;
    private final AdService ads;

    public SiteAdController(SiteAuthentication auth, SiteRequest requests, AdService ads) {
        this.auth = auth;
        this.requests = requests;
        this.ads = ads;
    }

    @PostMapping("/ads")
    public ApiResult<?> submit(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, Submission.class);
        return ApiResult.success(ads.siteSubmit(verified.site(), verified.input()));
    }

    @GetMapping("/ads/{id}")
    public ApiResult<?> detail(HttpServletRequest request, HttpServletResponse response, @PathVariable long id) {
        return ApiResult.success(ads.siteDetail(verifyEmpty(request, response), id));
    }

    @PostMapping("/ads/{id}/withdraw")
    public ApiResult<?> withdraw(HttpServletRequest request, HttpServletResponse response, @PathVariable long id) {
        return ApiResult.success(ads.siteWithdraw(verifyEmpty(request, response), id));
    }

    private SignedSite verifyEmpty(HttpServletRequest request, HttpServletResponse response) {
        var site = auth.verify(request, new byte[0]);
        response.setHeader("X-Trace-Id", MDC.get("traceId"));
        return site;
    }

    @PutMapping("/products")
    public ApiResult<?> catalog(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, CatalogProduct.class);
        ads.catalog(verified.site(), verified.input());
        return ApiResult.success(null);
    }
}

