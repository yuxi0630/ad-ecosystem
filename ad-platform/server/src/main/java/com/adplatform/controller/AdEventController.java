package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.BillingService;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdEventController {
    public record Event(@NotNull UUID eventId,@NotNull UUID deliveryId,@NotNull OffsetDateTime timestamp) {}
    private final SiteRequest requests;
    private final BillingService billing;
    public AdEventController(SiteRequest requests, BillingService billing) {
        this.requests = requests;
        this.billing = billing;
    }

    @PostMapping({"/api/site/events/impression","/api/events/impression"})
    public ApiResult<?> impression(HttpServletRequest request,HttpServletResponse response) throws IOException {
        return event(request,response,true);
    }

    @PostMapping({"/api/site/events/click","/api/events/click"})
    public ApiResult<?> click(HttpServletRequest request,HttpServletResponse response) throws IOException {
        return event(request,response,false);
    }

    private ApiResult<?> event(HttpServletRequest request,HttpServletResponse response,boolean impression) throws IOException {
        var verified = requests.read(request,response,Event.class);
        var input = verified.input();
        return ApiResult.success(billing.event(verified.site(),impression,input.deliveryId(),input.eventId(),input.timestamp()));
    }
}

