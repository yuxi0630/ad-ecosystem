package com.socialmedia.service;

import com.socialmedia.dao.SocialDao;
import com.socialmedia.dao.SocialDao.PendingContact;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountContactPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(AccountContactPublisher.class);
    private final SocialDao users;
    private final PlatformClient platform;

    public AccountContactPublisher(SocialDao users, PlatformClient platform) {
        this.users = users;
        this.platform = platform;
    }

    public void publishFor(String username) {
        try {
            var contact = users.pendingContact(username);
            if (contact != null) publish(contact);
        } catch (DataAccessException exception) {
            LOG.warn("account contact publication deferred due to local database error");
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void publishPending() {
        for (var contact : users.pendingContacts()) {
            if (!publish(contact)) break;
        }
    }

    private boolean publish(PendingContact contact) {
        try {
            platform.call("POST", "/api/site/identity/account-contact", Map.of(
                "accountSubject", contact.subject(), "channel", contact.channel(), "recipient", contact.recipient()));
            users.markContactPublished(contact.subject());
            return true;
        } catch (ResponseStatusException exception) {
            LOG.warn("account contact publication deferred status={}", exception.getStatusCode().value());
            return false;
        }
    }
}
