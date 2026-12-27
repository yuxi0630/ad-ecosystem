package com.adplatform.interceptor;

import com.adplatform.dao.AccountDao;
import com.adplatform.service.MemberService;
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
    private static final RequestMatcher BUSINESS = MATCHER.matcher("/api/business/**");
    private final RequestMatcherDelegatingAuthorizationManager permissions =
        RequestMatcherDelegatingAuthorizationManager.builder()
            .requestMatchers(paths(null, "/api/auth/csrf", "/api/auth/login", "/api/auth/register", "/api/auth/register/complete",
                    "/api/site/**", "/api/identity/sync", "/api/events/browse", "/api/events/impression", "/api/events/click",
                    "/api/ads/request")).permitAll()
            .requestMatchers(paths(null, "/api/admin/**")).hasRole("ADMIN")
            .requestMatchers(paths(null, "/api/advertiser/**")).hasRole("ADVERTISER")
            .requestMatchers(paths(null, "/api/merchant-connection")).hasAnyRole("ADVERTISER", "PUBLISHER")
            .requestMatchers(paths(null, "/api/member/**", "/api/members/**")).hasAnyRole("ADVERTISER", "PUBLISHER")
            .requestMatchers(paths(HttpMethod.GET, "/api/ad-positions", "/api/ad-slots")).hasAnyRole("ADMIN", "PUBLISHER")
            .requestMatchers(paths(null, "/api/ad-slots", "/api/ad-slots/**")).hasRole("PUBLISHER")
            .requestMatchers(paths(HttpMethod.DELETE, "/api/ads/{id}")).hasRole("ADVERTISER")
            .requestMatchers(paths(null, "/api/**")).authenticated()
            .anyRequest().denyAll()
            .build();

    private final AccountDao accounts;
    private final MemberService members;

    public MvcInterceptors(AccountDao accounts, MemberService members) {
        this.accounts = accounts;
        this.members = members;
    }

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

        if (signedIn) {
            var account = accounts.account(authentication.getName());
            if (account == null || !"ACTIVE".equals(account.status())) {
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityContextHolder.clearContext();
                return reject(response, 401, "账号已停用或会话失效");
            }
            if (BUSINESS.matches(request) && !members.eligible(authentication.getName())) {
                return reject(response, 403, "会员尚未审核通过或已停用");
            }
        }
        var decision = permissions.authorize(() -> authentication, request);
        if (decision != null && decision.isGranted()) return true;
        return signedIn
            ? reject(response, 403, "无权限访问")
            : reject(response, 401, "请登录或会话已失效");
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
