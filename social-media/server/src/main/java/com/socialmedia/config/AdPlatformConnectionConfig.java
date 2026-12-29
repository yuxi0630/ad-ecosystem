package com.socialmedia.config;

import com.adecosystem.connection.MediaConnectionController;
import com.adecosystem.connection.SiteConnection;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.ObjectMapper;

@Configuration
@Import({com.adecosystem.connection.MediaPositionController.class, MediaConnectionController.class, com.adecosystem.connection.MediaRegistrationController.class})
public class AdPlatformConnectionConfig {
    @Bean
    com.adecosystem.admin.MediaAdminDao mediaAdminDao(org.springframework.jdbc.core.JdbcTemplate db) {
        return new com.adecosystem.admin.MediaAdminDao(db, true);
    }

    @Bean
    com.adecosystem.admin.MediaAdminController mediaAdminController(
            com.adecosystem.admin.MediaAdminDao dao, com.adecosystem.connection.MediaConnectionAccess access) {
        return new com.adecosystem.admin.MediaAdminController(dao, access);
    }

    @Bean
    com.adecosystem.connection.MediaRegistrationAuthorization mediaRegistrationAuthorization(
            org.springframework.jdbc.core.JdbcTemplate db, ObjectMapper mapper, SiteConnection connection,
            com.adecosystem.connection.MediaConnectionAccess access) {
        return new com.adecosystem.connection.MediaRegistrationAuthorization(db,mapper,connection,access);
    }

    @Bean
    com.adecosystem.connection.MediaConnectionAccess mediaConnectionAccess(org.springframework.jdbc.core.JdbcTemplate db) {
        return new com.adecosystem.connection.MediaConnectionAccess(db);
    }

    @Bean
    SiteConnection siteConnection(ObjectMapper mapper,
                                  @Value("${SITE_PUBLIC_URL:http://localhost:3004}") URI site,
                                  @Value("${PLATFORM_PUBLIC_URL:http://localhost:3002}") URI platformPublic,
                                  @Value("${PLATFORM_API_URL:http://127.0.0.1:8082}") URI platformApi,
                                  @Value("${spring.datasource.url}") String databaseUrl) {
        return new SiteConnection(mapper, site, platformPublic, platformApi, "social-media", "publisher", databaseUrl,
            "/api/ad-platform/callback", "/ad-platform");
    }
}
