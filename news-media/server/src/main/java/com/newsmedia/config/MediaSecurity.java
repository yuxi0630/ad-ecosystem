package com.newsmedia.config;

import com.newsmedia.interceptor.RequestLoggingInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;


@Configuration
public class MediaSecurity {
    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a.requestMatchers("/api/**").permitAll().anyRequest().denyAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((q, s, x) -> failure(q, s, 401, "UNAUTHORIZED", "请登录"))
                .accessDeniedHandler((q, s, x) -> failure(q, s, 403, "FORBIDDEN", "无权限或会话校验已失效")))

            .requestCache(c -> c.disable()).build();
    }

    private static void failure(HttpServletRequest request, HttpServletResponse response, int status, String code, String message) throws IOException {
        RequestLoggingInterceptor.logBeforeMvc(request, response, status);
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"data\":null}");
    }

}

