package com.socialmedia.service;

import com.adecosystem.connection.SiteConnection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class PlatformClient extends com.adecosystem.media.service.PlatformClient {
    public PlatformClient(ObjectMapper mapper, @Value("${PLATFORM_API_URL:http://127.0.0.1:8082}") String base,
                          @Value("${SITE_API_KEY:}") String apiKey, @Value("${SITE_API_SECRET:}") String secret,
                          SiteConnection connection) {
        super(mapper, base, apiKey, secret, connection);
    }
}
