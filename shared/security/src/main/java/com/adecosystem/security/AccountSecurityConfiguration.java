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
    @Bean AccountSecurityFilter accountSecurityFilter(AccountSecurity security,ObjectMapper mapper,@Value("${spring.application.name}") String application,VisitorIdentityLifecycle lifecycle) {
        var filter=new AccountSecurityFilter(security,mapper,application);filter.setIdentityLifecycle(lifecycle);return filter;
    }
    @Bean VisitorIdentityLifecycle visitorIdentityLifecycle(JdbcTemplate db,@Value("${spring.application.name}") String application,
            org.springframework.core.env.Environment env,org.springframework.beans.factory.ObjectProvider<VisitorIdentityLifecycle.Reporter> reporter) {
        return new VisitorIdentityLifecycle(db,application,env.getProperty(application.toUpperCase().replace('-','_')+"_COOKIE_SECURE",Boolean.class,false),reporter.getIfAvailable());
    }
    @Bean org.springframework.boot.ApplicationRunner visitorIdentityMigration(VisitorIdentityLifecycle lifecycle) {
        return args -> lifecycle.migrate();
    }
    @Bean FilterRegistrationBean<AccountSecurityFilter> accountSecurityFilterRegistration(AccountSecurityFilter filter) {
        var registration=new FilterRegistrationBean<>(filter);registration.setEnabled(false);return registration;
    }
}
