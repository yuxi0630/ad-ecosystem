package com.newsmedia.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.intercept.RequestMatcherDelegatingAuthorizationManager;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MvcInterceptors implements WebMvcConfigurer {
    private static final PathPatternRequestMatcher.Builder MATCHER = PathPatternRequestMatcher.withDefaults();
    private final RequestMatcherDelegatingAuthorizationManager permissions =
        RequestMatcherDelegatingAuthorizationManager.builder()
            .requestMatchers(paths(null, "/api/admin/**")).authenticated()
            .requestMatchers(paths(HttpMethod.PUT, "/api/account/password")).authenticated()
            .requestMatchers(paths(HttpMethod.GET, "/api/ad-positions")).authenticated()
            .requestMatchers(paths(HttpMethod.PUT, "/api/ad-positions/*")).authenticated()
            .requestMatchers(paths(HttpMethod.POST, "/api/publisher-authorization/positions")).permitAll()
            .requestMatchers(paths(HttpMethod.GET, "/api/ad-platform/authorization")).permitAll()
            .requestMatchers(paths(HttpMethod.GET, "/api/publisher-authorization")).permitAll()
            .requestMatchers(paths(HttpMethod.POST, "/api/publisher-authorization/exchange", "/api/publisher-authorization/credentials")).permitAll()
            .requestMatchers(paths(HttpMethod.POST, "/api/publisher-authorization")).authenticated()
            .requestMatchers(paths(HttpMethod.GET, "/api/ad-platform", "/api/ad-platform/callback")).authenticated()
            .requestMatchers(paths(HttpMethod.POST, "/api/ad-platform")).authenticated()
            .requestMatchers(paths(HttpMethod.GET, "/api/auth/csrf", "/api/auth/session", "/api/articles",
                    "/api/articles/*", "/api/articles/*/comments",
                    "/api/content-categories", "/api/ad", "/api/ad-config", "/api/identity/**")).permitAll()
            .requestMatchers(paths(HttpMethod.POST, "/api/auth/login", "/api/auth/register", "/api/identity/consent", "/api/identity/revalidate",
                    "/api/events/impression", "/api/events/click")).permitAll()
            .requestMatchers(paths(HttpMethod.POST, "/api/articles/*/comments")).authenticated()
            .requestMatchers(paths(HttpMethod.GET, "/api/articles/*/like")).permitAll()
            .requestMatchers(paths(HttpMethod.PUT, "/api/articles/*/like")).authenticated()
            .requestMatchers(paths(HttpMethod.GET, "/api/reader/profile", "/api/reader/comments", "/api/reader/likes")).authenticated()
            .requestMatchers(paths(HttpMethod.PUT, "/api/reader/profile")).authenticated()
            .requestMatchers(paths(HttpMethod.DELETE, "/api/comments/*")).authenticated()
            .anyRequest().denyAll()
            .build();

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RequestLoggingInterceptor()).order(-1);
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
                return authorize(request, response);
            }
        });
    }

    private boolean authorize(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean signedIn = authentication != null && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken);
        var decision = permissions.authorize(() -> authentication, request);
        if (decision != null && decision.isGranted()) return true;
        return signedIn
            ? reject(response, 403, "无权限访问")
            : reject(response, 401, "请登录");
    }

    private static boolean reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        String code = status == 401 ? "UNAUTHORIZED" : "FORBIDDEN";
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"data\":null}");
        return false;
    }

    private static RequestMatcher[] paths(HttpMethod method, String... patterns) {
        return Arrays.stream(patterns).map(pattern -> MATCHER.matcher(method, pattern)).toArray(RequestMatcher[]::new);
    }
}
