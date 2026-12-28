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
        if (!platform.configured()) return;
        try {
            String target=platform.contactPublicationTarget();
            var contact = users.pendingContactForTarget(username,target);
            if (contact != null) publish(contact,target);
        } catch (DataAccessException exception) {
            LOG.warn("account contact publication deferred due to local database error");
        }
    }

    @Scheduled(fixedDelay = 5000)
    public void publishPending() {
        if (!platform.configured()) return;
        String target=platform.contactPublicationTarget();
        for (var contact : users.pendingContactsForTarget(target)) {
            if (!publish(contact,target)) break;
        }
    }

    private boolean publish(PendingContact contact,String target) {
        try {
            if (!java.util.Objects.equals(target,platform.contactPublicationTarget())) return false;
            platform.call("POST", "/api/site/identity/account-contact", Map.of(
                "accountSubject", contact.subject(), "channel", contact.channel(), "recipient", contact.recipient(),
                "authorized", contact.allowed(), "consentVersion", contact.version()));
            if (!java.util.Objects.equals(target,platform.contactPublicationTarget())) return false;
            users.markContactPublishedToTarget(contact.subject(), contact.version(),target);
            return true;
        } catch (ResponseStatusException exception) {
            LOG.warn("account contact publication deferred status={}", exception.getStatusCode().value());
            return false;
        }
    }
}
