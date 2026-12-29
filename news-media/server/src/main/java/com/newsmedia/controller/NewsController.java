package com.newsmedia.controller;

import com.newsmedia.dto.ApiResult;
import com.newsmedia.service.NewsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class NewsController {
    record CommentInput(@NotBlank @Size(max = 300) String body) {}
    private final NewsService service;
    public NewsController(NewsService service) { this.service = service; }

    @GetMapping("/articles")
    public ApiResult<?> list() { return ApiResult.success(service.articles()); }

    @GetMapping("/articles/{id}")
    public ApiResult<?> detail(@PathVariable long id) { return ApiResult.success(service.article(id)); }

    @GetMapping("/content-categories")
    public ApiResult<?> categories() { return ApiResult.success(service.categories()); }

    @GetMapping("/articles/{id}/comments")
    public ApiResult<?> comments(@PathVariable long id, Principal principal) {
        return ApiResult.success(service.commentsForViewer(id, principal == null ? null : principal.getName()));
    }

    @PostMapping("/articles/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> comment(@PathVariable long id, @Valid @RequestBody CommentInput input, Principal principal) {
        var username = principal == null ? null : principal.getName();
        return ApiResult.success(service.comment(id, username, input.body()));
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@PathVariable long id, Principal principal) {
        service.deleteComment(id, principal == null ? null : principal.getName());
    }
}

