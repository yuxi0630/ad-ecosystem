package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.service.FavoriteService;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {
    private final FavoriteService service;
    public FavoriteController(FavoriteService service) {this.service=service;}
    @GetMapping public ApiResult<?> list(Principal user) {return ApiResult.success(service.list(user.getName()));}
    @GetMapping("/{id}") public ApiResult<?> contains(Principal user,@PathVariable long id) {return ApiResult.success(service.contains(user.getName(),id));}
    @PutMapping("/{id}") public ApiResult<?> save(Principal user,@PathVariable long id) {service.save(user.getName(),id);service.synchronize(user.getName(),id);return ApiResult.success(null);}
    @DeleteMapping("/{id}") public ApiResult<?> remove(Principal user,@PathVariable long id) {service.remove(user.getName(),id);service.synchronize(user.getName(),id);return ApiResult.success(null);}
}
