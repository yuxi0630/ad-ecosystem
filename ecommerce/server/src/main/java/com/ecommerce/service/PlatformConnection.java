package com.ecommerce.service;

import com.adecosystem.connection.SiteConnection;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class PlatformConnection extends SiteConnection {
    private final String merchant;
    private org.springframework.jdbc.core.JdbcTemplate notifications;

    @org.springframework.beans.factory.annotation.Autowired
    void setNotifications(org.springframework.jdbc.core.JdbcTemplate notifications) { this.notifications = notifications; }

    @Override protected void credentialChanged() {
        if (notifications != null) notifications.execute("NOTIFY ecommerce_catalog_changed");
    }

    public PlatformConnection(ObjectMapper mapper,
                              @Value("${SITE_PUBLIC_URL:http://localhost:3001}") URI site,
                              @Value("${PLATFORM_PUBLIC_URL:http://localhost:3002}") URI platformPublic,
                              @Value("${PLATFORM_API_URL:http://127.0.0.1:8082}") URI platformApi,
                              @Value("${ECOMMERCE_LINKED_MERCHANT:ecommerce}") String merchant,
                              @Value("${spring.datasource.url}") String databaseUrl) {
        super(mapper, site, platformPublic, platformApi, "ecommerce", merchant, databaseUrl,
            "/api/merchant/ad-platform/callback", "/sync-products");
        this.merchant = merchant;
    }

    public boolean isEligible(String username) { return merchant.equals(username); }

    public String start(String username, HttpSession session, Long productId) {
        requireMerchant(username);
        return super.start(session, productId);
    }

    public URI complete(String username, HttpSession session, UUID code, String state) {
        requireMerchant(username);
        return super.complete(session, code, state);
    }

    private void requireMerchant(String username) {
        if (!isEligible(username)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只有商城运营账号可以连接广告平台");
    }
}
