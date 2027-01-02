package com.newsmedia.config;

import com.newsmedia.interceptor.RequestLoggingInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;


@org.springframework.context.annotation.Import(com.adecosystem.security.AccountSecurityConfiguration.class)
@Configuration
public class MediaSecurity {
    @Bean com.adecosystem.security.VisitorIdentityLifecycle.Reporter historyReporter(com.newsmedia.service.PlatformClient platform) {
        return link -> platform.call("POST", "/api/site/identity/account-history", link);
    }
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    SecurityFilterChain security(HttpSecurity http, com.adecosystem.security.AccountSecurityFilter accountSecurityFilter, com.adecosystem.security.VisitorIdentityLifecycle visitorIdentityLifecycle) throws Exception {
        return http.csrf(c -> c.ignoringRequestMatchers("/api/publisher-authorization/positions", "/api/publisher-authorization/exchange", "/api/publisher-authorization/credentials")).authorizeHttpRequests(a -> a.requestMatchers("/api/**").permitAll().anyRequest().denyAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((q, s, x) -> failure(q, s, 401, "UNAUTHORIZED", "请登录"))
                .accessDeniedHandler((q, s, x) -> failure(q, s, 403, "FORBIDDEN", "无权限或会话校验已失效")))
            .logout(l -> l.addLogoutHandler(visitorIdentityLifecycle).logoutUrl("/api/auth/logout").deleteCookies("NEWS_MEDIA_SESSION")
                .logoutSuccessHandler((q, s, a) -> s.setStatus(204)))
            .requestCache(c -> c.disable())
            .addFilterAfter(accountSecurityFilter, org.springframework.security.web.csrf.CsrfFilter.class).build();
    }

    private static void failure(HttpServletRequest request, HttpServletResponse response, int status, String code, String message) throws IOException {
        RequestLoggingInterceptor.logBeforeMvc(request, response, status);
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"data\":null}");
    }

}

