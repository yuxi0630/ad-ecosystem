package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.OperationLogService;
import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/operation-logs")
public class OperationLogController {
    private final OperationLogService service;

    public OperationLogController(OperationLogService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResult<?> list(@RequestParam(required = false) Long operatorId,
                             @RequestParam(required = false) String module, @RequestParam(required = false) String action,
                             @RequestParam(required = false) String result, @RequestParam(required = false) String traceId,
                             @RequestParam(required = false) OffsetDateTime startTime,
                             @RequestParam(required = false) OffsetDateTime endTime,
                             @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResult.success(service.list(operatorId, module, action, result, traceId, startTime, endTime, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<?> detail(@PathVariable long id) {
        return ApiResult.success(service.detail(id));
    }
}

