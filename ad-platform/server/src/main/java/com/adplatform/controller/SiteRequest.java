package com.adplatform.controller;

import com.adplatform.model.SignedSite;
import com.adplatform.service.SiteAuthentication;
import jakarta.servlet.http.*;
import jakarta.validation.Validator;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class SiteRequest {
    public record Verified<T>(SignedSite site, T input) {}
    private final SiteAuthentication auth;
    private final ObjectMapper mapper;
    private final Validator validator;

    public SiteRequest(SiteAuthentication auth, ObjectMapper mapper, Validator validator) {
        this.auth = auth;
        this.mapper = mapper;
        this.validator = validator;
    }

    public <T> Verified<T> read(HttpServletRequest request, HttpServletResponse response, Class<T> type) throws IOException {
        byte[] body = request.getInputStream().readNBytes(32_769);
        if (body.length > 32_768) throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "请求体过大");
        var site = auth.verify(request, body);
        response.setHeader("X-Trace-Id", MDC.get("traceId"));
        try {
            T input = mapper.readValue(body, type);
            if (input != null && validator.validate(input).isEmpty()) return new Verified<>(site, input);
        } catch (JacksonException ignored) {
            // Report malformed JSON as a client error.
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求字段无效");
    }
}

