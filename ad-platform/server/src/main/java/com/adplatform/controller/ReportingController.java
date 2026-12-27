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
        @RequestParam(required = false) Long slotId,@RequestParam(required = false) Long advertiserId,
        @RequestParam(defaultValue = "false") boolean daily) {
        return ApiResult.success(service.statistics(user,new ReportingFilter(from,to,adId,mediaSiteId,slotId,advertiserId),daily));
    }

    @GetMapping("/statistics/charges")
    public ApiResult<?> charges(Authentication user, @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to, @RequestParam(required = false) Long adId,
        @RequestParam(required = false) UUID mediaSiteId, @RequestParam(required = false) Long slotId) {
        return ApiResult.success(service.charges(user,new ReportingFilter(from,to,adId,mediaSiteId,slotId)));
    }

    @GetMapping("/settlements")
    public ApiResult<?> settlements(Authentication user) { return ApiResult.success(service.settlements(user)); }

    @GetMapping("/reporting/options")
    public ApiResult<?> options(Authentication user) { return ApiResult.success(service.options(user)); }

    @GetMapping("/billing/records")
    public ApiResult<?> records(Authentication user,
        @RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to,
        @RequestParam(required=false) Long adId,@RequestParam(required=false) Long advertiserId,
        @RequestParam(required=false) UUID mediaSiteId,@RequestParam(required=false) Long slotId,
        @RequestParam(required=false) String result,@RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="10") int pageSize) {
        return ApiResult.success(service.records(user,new ReportingFilter(from,to,adId,mediaSiteId,slotId,advertiserId),result,page,pageSize));
    }

    @GetMapping("/settlements/history")
    public ApiResult<?> history(Authentication user,
        @RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to,
        @RequestParam String kind,@RequestParam(required=false) Long memberId,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) {
        return ApiResult.success(service.statements(user,new ReportingFilter(from,to,null,null,null),kind,memberId,page,pageSize));
    }

    @GetMapping("/settlements/{id}/records")
    public ApiResult<?> statementRecords(Authentication user,@PathVariable long id,
        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int pageSize) {
        return ApiResult.success(service.statementRecords(user,id,page,pageSize));
    }

    @PostMapping("/admin/settlements/close")
    public ApiResult<?> close() { return ApiResult.success(service.closeDays()); }
}

