package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.dto.ShopRequests.*;
import com.ecommerce.service.ProductService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductService service;
    public ProductController(ProductService service) { this.service = service; }

    @GetMapping("/products")
    public ApiResult<?> products() { return ApiResult.success(service.list()); }

    @GetMapping("/products/{id}")
    public ApiResult<?> product(@PathVariable long id) { return ApiResult.success(service.visible(id)); }

    @GetMapping("/products/{id}/reviews")
    public ApiResult<?> reviews(@PathVariable long id) { return ApiResult.success(service.reviews(id)); }

    @GetMapping("/merchant/products")
    public ApiResult<?> own(Principal principal) { return ApiResult.success(service.own(principal.getName())); }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> create(Principal principal, @Valid @RequestBody ProductInput input) {
        return ApiResult.success(service.create(principal.getName(), input));
    }

    @PutMapping("/products/{id}")
    public ApiResult<?> update(Principal principal, @PathVariable long id, @Valid @RequestBody ProductInput input) {
        return ApiResult.success(service.update(principal.getName(), id, input));
    }

    @PutMapping("/products/{id}/status")
    public ApiResult<?> status(Principal principal, @PathVariable long id, @Valid @RequestBody Status input) {
        service.status(principal.getName(), id, input.status());
        return ApiResult.success(null);
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal principal, @PathVariable long id) {
        service.status(principal.getName(), id, "DELETED");
    }

    @GetMapping("/categories")
    public ApiResult<?> categories() { return ApiResult.success(service.categories()); }

    @GetMapping("/tags")
    public ApiResult<?> tags() { return ApiResult.success(service.tags()); }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> addCategory(@Valid @RequestBody Name input) {
        service.addCategory(input.name());
        return ApiResult.success(input.name());
    }

    @PostMapping("/tags")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> addTag(@Valid @RequestBody Name input) {
        service.addTag(input.name());
        return ApiResult.success(input.name());
    }
}

