package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.model.ReportingFilter;
import com.adplatform.service.ReportingService;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReportingController {
    private final ReportingService service;
    public ReportingController(ReportingService service) { this.service = service; }

    @GetMapping("/statistics")
    public ApiResult<?> statistics(Authentication user,
        @RequestParam(required = false) LocalDate from,@RequestParam(required = false) LocalDate to,
        @RequestParam(required = false) Long adId,@RequestParam(required = false) UUID mediaSiteId,
        @RequestParam(required = false) Long slotId,@RequestParam(defaultValue = "false") boolean daily) {
        return ApiResult.success(service.statistics(user,new ReportingFilter(from,to,adId,mediaSiteId,slotId),daily));
    }

    @GetMapping("/statistics/charges")
    public ApiResult<?> charges(Authentication user, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Long adId,
        @RequestParam(required = false) UUID mediaSiteId, @RequestParam(required = false) Long slotId) {
        return ApiResult.success(service.charges(user,new ReportingFilter(from,to,adId,mediaSiteId,slotId)));
    }

    @GetMapping("/settlements")
    public ApiResult<?> settlements(Authentication user) { return ApiResult.success(service.settlements(user)); }

    @PostMapping("/admin/settlements/close")
    public ApiResult<?> close() { return ApiResult.success(service.closeDays()); }
}

