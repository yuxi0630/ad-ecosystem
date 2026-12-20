package com.socialmedia.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

public class RequestLoggingInterceptor implements AsyncHandlerInterceptor {
    private static final Logger LOG = LoggerFactory.getLogger(RequestLoggingInterceptor.class);
    private static final String TRACE = RequestLoggingInterceptor.class.getName() + ".trace";
    private static final String START = RequestLoggingInterceptor.class.getName() + ".start";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String traceId = (String) request.getAttribute(TRACE);
        if (traceId == null) {
            traceId = UUID.randomUUID().toString();
            request.setAttribute(TRACE, traceId);
            request.setAttribute(START, System.nanoTime());
            response.setHeader("X-Trace-Id", traceId);
        }
        MDC.put("traceId", traceId);
        return true;
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        MDC.remove("traceId");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception failure) {
        try {
            Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            int status = response.getStatus();
            if (failure != null && status < 400) status = 500;
            long elapsed = (System.nanoTime() - (long) request.getAttribute(START)) / 1_000_000;
            LOG.atLevel(level(status)).log("request method={} route={} status={} elapsedMs={}",
                request.getMethod(), route == null ? "(unmatched)" : route, status, elapsed);
        } finally {
            MDC.remove("traceId");
        }
    }

    public static void logBeforeMvc(HttpServletRequest request, HttpServletResponse response, int status) {
        String traceId = UUID.randomUUID().toString();
        response.setHeader("X-Trace-Id", traceId);
        try (var trace = MDC.putCloseable("traceId", traceId)) {
            LOG.atLevel(level(status)).log("request method={} status={} stage=security", request.getMethod(), status);
        }
    }

    private static Level level(int status) {
        if (status >= 500) return Level.ERROR;
        return status == 401 || status == 403 ? Level.WARN : Level.INFO;
    }
}
