package com.adplatform.config;

import com.adplatform.interceptor.RequestLoggingInterceptor;

import com.adplatform.dao.AccountDao;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;

@org.springframework.context.annotation.Import(com.adecosystem.security.AccountSecurityConfiguration.class)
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
  SecurityFilterChain security(HttpSecurity http, com.adecosystem.security.AccountSecurityFilter accountSecurityFilter, com.adecosystem.security.VisitorIdentityLifecycle visitorIdentityLifecycle) throws Exception {
    http
      .csrf(c -> c.ignoringRequestMatchers("/api/site/**", "/api/events/browse", "/api/events/impression", "/api/events/click", "/api/ads/request"))
      .authorizeHttpRequests(a -> a.requestMatchers("/api/**").permitAll().anyRequest().denyAll())
      .exceptionHandling(e ->
        e
          .authenticationEntryPoint((q, s, x) -> rejectBeforeMvc(q, s, 401, "请登录或会话已失效"))
          .accessDeniedHandler((q, s, x) -> rejectBeforeMvc(q, s, 403, "无权限或 CSRF 令牌已失效，请刷新重试"))
      )
      .logout(l ->
        l
          .addLogoutHandler(visitorIdentityLifecycle).logoutUrl("/api/auth/logout")
          .invalidateHttpSession(true)
          .clearAuthentication(true)
          .deleteCookies("AD_PLATFORM_SESSION")
          .logoutSuccessHandler((q, s, a) -> {
                    RequestLoggingInterceptor.logBeforeMvc(q, s, 204);
                    s.setStatus(204);
                })
      )
      .requestCache(c -> c.disable());
    http.addFilterAfter(accountSecurityFilter, org.springframework.security.web.csrf.CsrfFilter.class);
    return http.build();
  }

  private static void rejectBeforeMvc(HttpServletRequest request, HttpServletResponse response, int status, String message)
      throws IOException {
    RequestLoggingInterceptor.logBeforeMvc(request, response, status);
    error(response, status, message);
  }

  public static void error(
    HttpServletResponse s,
    int status,
    String message
  ) throws IOException {
    s.setStatus(status);
    s.setContentType("application/json;charset=UTF-8");
    String code = status == 401 ? "UNAUTHORIZED" : "FORBIDDEN";
    s.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\",\"data\":null}");
  }
}
