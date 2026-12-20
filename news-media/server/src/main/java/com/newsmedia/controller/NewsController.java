package com.newsmedia.controller;

import com.newsmedia.dto.ApiResult;
import com.newsmedia.service.NewsService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class NewsController {
    private final NewsService service;
    public NewsController(NewsService service) { this.service = service; }

    @GetMapping("/articles")
    public ApiResult<?> list() { return ApiResult.success(service.articles()); }

    @GetMapping("/articles/{id}")
    public ApiResult<?> detail(@PathVariable long id) { return ApiResult.success(service.article(id)); }

    @GetMapping("/content-categories")
    public ApiResult<?> categories() { return ApiResult.success(service.categories()); }
}

