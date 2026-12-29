package com.adecosystem.admin;

import com.adecosystem.connection.MediaConnectionAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** All management reads and writes require a currently enabled site administrator. */
@RestController
@RequestMapping("/api/admin")
public class MediaAdminController {
    public record UserStatus(@NotNull Boolean enabled) {}
    public record Visibility(@NotNull Boolean hidden) {}
    private final MediaAdminDao dao;
    private final MediaConnectionAccess access;

    public MediaAdminController(MediaAdminDao dao, MediaConnectionAccess access) {
        this.dao = dao;
        this.access = access;
    }

    @GetMapping("/users")
    public Map<String, Object> users(Principal principal) {
        access.requireAdministrator(principal);
        return reply(dao.users());
    }

    @PutMapping("/users/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void userStatus(Principal principal, @PathVariable long id, @Valid @RequestBody UserStatus input) {
        access.requireAdministrator(principal);
        requireChanged(dao.setUserEnabled(id, input.enabled()));
    }

    @GetMapping("/content")
    public Map<String, Object> content(Principal principal) {
        access.requireAdministrator(principal);
        return reply(dao.content());
    }

    @PutMapping("/content/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void contentStatus(Principal principal, @PathVariable long id, @Valid @RequestBody Visibility input) {
        access.requireAdministrator(principal);
        requireChanged(dao.setContentHidden(id, input.hidden()));
    }

    @GetMapping("/content/{id}")
    public Map<String, Object> detail(Principal principal, @PathVariable long id) {
        access.requireAdministrator(principal);
        var detail = dao.detail(id);
        if (detail == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "内容不存在");
        return reply(detail);
    }

    @GetMapping("/content/{id}/image")
    public ResponseEntity<byte[]> image(Principal principal, @PathVariable long id) {
        access.requireAdministrator(principal);
        var image = dao.image(id);
        if (image == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "图片不存在");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.parseMediaType(image.contentType())).body(image.bytes());
    }

    @GetMapping("/comments")
    public Map<String, Object> comments(Principal principal) {
        access.requireAdministrator(principal);
        return reply(dao.comments());
    }

    @PutMapping("/comments/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void commentStatus(Principal principal, @PathVariable long id, @Valid @RequestBody Visibility input) {
        access.requireAdministrator(principal);
        requireChanged(dao.setCommentHidden(id, input.hidden()));
    }

    private static Map<String, Object> reply(Object data) {
        return Map.of("code", "SUCCESS", "data", data);
    }

    private static void requireChanged(boolean changed) {
        if (!changed) throw new ResponseStatusException(HttpStatus.CONFLICT, "记录已变化、不存在或该账号受保护，请刷新后重试");
    }
}
