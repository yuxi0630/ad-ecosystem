package com.socialmedia.service;

import com.socialmedia.dao.AdEventDao;
import com.socialmedia.dao.AdReceiptDao;
import org.springframework.stereotype.Service;

@Service
public class AdEventService extends com.adecosystem.media.service.AdEventService {
    public AdEventService(AdEventDao events, AdReceiptDao receipts, PlatformClient platform) {
        super(events, receipts, platform);
    }
}
