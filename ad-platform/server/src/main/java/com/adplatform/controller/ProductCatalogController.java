package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.dto.ProductRequests.CatalogProduct;
import com.adplatform.service.ProductCatalogService;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ProductCatalogController {
    private final ProductCatalogService service;
    private final SiteRequest requests;
    public ProductCatalogController(ProductCatalogService service, SiteRequest requests) {
        this.service = service;
        this.requests = requests;
    }

    @GetMapping("/advertiser/products")
    public ApiResult<?> products(Principal user) { return ApiResult.success(service.products(user.getName())); }

    @PostMapping("/advertiser/products/{id}/bind")
    public ApiResult<?> bind(Principal user, @PathVariable long id) {
        service.bindProduct(user.getName(), id);
        return ApiResult.success(null);
    }

    @PutMapping("/site/products")
    public ApiResult<?> catalog(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, CatalogProduct.class);
        service.catalog(verified.site(), verified.input());
        return ApiResult.success(verified.input().deleted() ? Map.of("deletionProcessed", true) : null);
    }
}
