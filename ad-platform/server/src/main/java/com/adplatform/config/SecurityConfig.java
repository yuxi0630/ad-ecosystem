package com.adplatform.config;

import com.adplatform.dao.AccountDao;
import com.adplatform.service.MemberService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {

  @Bean
  PasswordEncoder encoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  UserDetailsService users(AccountDao dao) {
    return name -> {
      var a = dao.account(name);
      if (a == null) throw new UsernameNotFoundException("账号或密码错误");
      return User.withUsername(name)
        .password(a.passwordHash())
        .roles(a.role())
        .disabled(!"ACTIVE".equals(a.status()))
        .build();
    };
  }

  @Bean
  AuthenticationManager manager(
    UserDetailsService users,
    PasswordEncoder encoder
  ) {
    var provider = new DaoAuthenticationProvider(users);
    provider.setPasswordEncoder(encoder);
    return new ProviderManager(provider);
  }

  @Bean
  SecurityFilterChain security(
    HttpSecurity http,
    AccountDao dao,
    MemberService service
  ) throws Exception {
    http
      .authorizeHttpRequests(a ->
        a
          .requestMatchers(
            "/api/auth/csrf",
            "/api/auth/login",
            "/api/auth/register"
          )
          .permitAll()
          .requestMatchers("/api/admin/**")
          .hasRole("ADMIN")
          .requestMatchers("/api/member/**")
          .hasAnyRole("ADVERTISER", "PUBLISHER")
          .requestMatchers("/api/**")
          .authenticated()
          .anyRequest()
          .denyAll()
      )
      .exceptionHandling(e ->
        e
          .authenticationEntryPoint((q, s, x) ->
            error(s, 401, "请登录或会话已失效")
          )
          .accessDeniedHandler((q, s, x) ->
            error(s, 403, "无权限或 CSRF 令牌已失效，请刷新重试")
          )
      )
      .logout(l ->
        l
          .logoutUrl("/api/auth/logout")
          .invalidateHttpSession(true)
          .clearAuthentication(true)
          .deleteCookies("AD_PLATFORM_SESSION")
          .logoutSuccessHandler((q, s, a) -> s.setStatus(204))
      )
      .requestCache(c -> c.disable());
    http.addFilterAfter(
      new OncePerRequestFilter() {
        protected void doFilterInternal(
          HttpServletRequest q,
          HttpServletResponse s,
          FilterChain chain
        ) throws ServletException, IOException {
          var auth = SecurityContextHolder.getContext().getAuthentication();
          if (
            auth != null &&
            auth.isAuthenticated() &&
            !"anonymousUser".equals(auth.getName())
          ) {
            var account = dao.account(auth.getName());
            if (account == null || !"ACTIVE".equals(account.status())) {
              if (q.getSession(false) != null) q.getSession(false).invalidate();
              SecurityContextHolder.clearContext();
              error(s, 401, "账号已停用或会话失效");
              return;
            }
            if (
              q.getRequestURI().startsWith("/api/business/") &&
              !service.eligible(auth.getName())
            ) {
              error(s, 403, "会员尚未审核通过或已停用");
              return;
            }
          }
          chain.doFilter(q, s);
        }
      },
      SecurityContextHolderFilter.class
    );
    return http.build();
  }

  public static void error(
    HttpServletResponse s,
    int status,
    String message
  ) throws IOException {
    s.setStatus(status);
    s.setContentType("application/json;charset=UTF-8");
    s.getWriter().write("{\"message\":\"" + message + "\"}");
  }
}
