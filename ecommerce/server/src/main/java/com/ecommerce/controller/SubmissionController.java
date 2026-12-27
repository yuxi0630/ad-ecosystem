package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {
    @RequestMapping({"", "/{id}/withdraw"})
    public void retired() {
        throw new ResponseStatusException(HttpStatus.GONE, "广告业务已迁移，请在广告平台创建广告并管理投放");
    }

}

