package com.ecommerce.config;
import com.adecosystem.connection.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;
@Configuration
@Import(MediaRegistrationController.class)
public class RegistrationAuthorizationConfig {
 @Bean MediaConnectionAccess registrationAccess(JdbcTemplate db) {return new MediaConnectionAccess(db);}
 @Bean MediaRegistrationAuthorization registrationAuthorization(JdbcTemplate db,ObjectMapper mapper,com.ecommerce.service.PlatformConnection connection,MediaConnectionAccess access) {
 return new MediaRegistrationAuthorization(db,mapper,connection,access);
 }
}
