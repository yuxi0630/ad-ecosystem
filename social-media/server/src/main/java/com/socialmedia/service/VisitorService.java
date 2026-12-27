package com.socialmedia.service;

import com.socialmedia.dao.VisitorDao;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class VisitorService extends com.adecosystem.media.service.VisitorService {
    public VisitorService(VisitorDao dao, PlatformClient platform,
                          @Value("${PLATFORM_PUBLIC_URL:http://localhost:3002}") URI publicPlatform) {
        super(dao, platform, publicPlatform);
    }
}
