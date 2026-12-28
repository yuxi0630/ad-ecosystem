package com.adecosystem.security;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.databind.ObjectMapper;

@Configuration
@org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
public class AccountSecurityConfiguration {
    @Bean AccountSecurity accountSecurity(JdbcTemplate db,PlatformTransactionManager manager,@Value("${spring.application.name}") String application) {
        return new AccountSecurity(db,manager,application.equals("ad-platform")?"accounts":"users",Clock.systemUTC());
    }
    @Bean AccountSecurityFilter accountSecurityFilter(AccountSecurity security,ObjectMapper mapper,@Value("${spring.application.name}") String application) {
        return new AccountSecurityFilter(security,mapper,application);
    }
    @Bean FilterRegistrationBean<AccountSecurityFilter> accountSecurityFilterRegistration(AccountSecurityFilter filter) {
        var registration=new FilterRegistrationBean<>(filter);registration.setEnabled(false);return registration;
    }
}
