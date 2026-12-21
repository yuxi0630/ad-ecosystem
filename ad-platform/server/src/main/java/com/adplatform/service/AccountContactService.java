package com.adplatform.service;

import com.adplatform.dao.AccountContactDao;
import com.adplatform.dao.IdentityDao;
import com.adplatform.model.SignedSite;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountContactService {
    private final IdentityDao identities;
    private final AccountContactDao contacts;
    private final String credentialKey;

    public AccountContactService(IdentityDao identities, AccountContactDao contacts,
                                 @Value("${app.credential-key}") String credentialKey) {
        this.identities = identities;
        this.contacts = contacts;
        this.credentialKey = credentialKey;
    }

    @Transactional
    public void register(SignedSite site, UUID account, String channel, String recipient) {
        String value = recipient.strip();
        if ("email".equals(channel)) {
            value = value.toLowerCase(Locale.ROOT);
            if (!value.matches("[a-z0-9_%+.-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)+")) throw invalidContact();
        } else if (!value.matches("\\+[1-9][0-9]{7,14}")) {
            throw invalidContact();
        }
        String key = fingerprint(channel, value);
        UUID profile = null;
        if ("ADVERTISER".equals(site.memberType())) {
            profile = accountProfile(site, account);
            identities.ensureProfile(profile);
        }
        contacts.register(site.siteId(), account, channel, key, profile);
    }

    static UUID accountProfile(SignedSite site, UUID account) {
        return UUID.nameUUIDFromBytes((site.siteId() + ":" + account).getBytes(StandardCharsets.UTF_8));
    }

    private String fingerprint(String channel, String recipient) {
        try {
            byte[] key = Base64.getDecoder().decode(credentialKey);
            if (key.length != 32) throw new IllegalArgumentException("Invalid platform key");
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("registered-ad-contact\n" + channel + "\n" + recipient)
                .getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "账号匹配暂不可用");
        }
    }

    private static ResponseStatusException invalidContact() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "注册联系方式无效");
    }
}
