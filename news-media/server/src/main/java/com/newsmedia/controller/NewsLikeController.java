package com.newsmedia.controller;

import com.newsmedia.dto.ApiResult;
import com.newsmedia.service.NewsLikeService;
import java.security.Principal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class NewsLikeController {
    public record Choice(@NotNull Boolean liked) {}
    private final NewsLikeService likes;
    public NewsLikeController(NewsLikeService likes) { this.likes = likes; }
    @GetMapping("/articles/{id}/like")
    public ApiResult<?> state(@PathVariable long id, Principal user) {
        return ApiResult.success(likes.state(id, user == null ? null : user.getName()));
    }
    @PutMapping("/articles/{id}/like")
    public ApiResult<?> set(@PathVariable long id, Principal user, @Valid @RequestBody Choice input) {
        return ApiResult.success(likes.set(id, user == null ? null : user.getName(), input.liked()));
    }
    @GetMapping("/reader/likes")
    public ApiResult<?> articles(Principal user) { return ApiResult.success(likes.articles(user == null ? null : user.getName())); }
}
