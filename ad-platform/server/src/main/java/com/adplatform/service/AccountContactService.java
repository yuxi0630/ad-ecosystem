package com.adplatform.service;

import com.adplatform.dao.AccountContactDao;
import com.adplatform.dao.IdentityDao;
import com.adplatform.model.SignedSite;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountContactService {
    private final IdentityDao identities;
    private final AccountContactDao contacts;
    private final PlatformCredentialKey credentialKey;

    public AccountContactService(IdentityDao identities, AccountContactDao contacts,
                                 PlatformCredentialKey credentialKey) {
        this.identities = identities;
        this.contacts = contacts;
        this.credentialKey = credentialKey;
    }

    @Transactional
    public void register(SignedSite site, UUID account, String channel, String recipient, boolean authorized, long version) {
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
        boolean changed = contacts.register(site.siteId(), account, channel, key, profile, authorized, version);
        if (changed && !authorized && profile != null) identities.clearAccount(profile);
    }

    public static UUID accountProfile(SignedSite site, UUID account) {
        return UUID.nameUUIDFromBytes((site.siteId() + ":" + account).getBytes(StandardCharsets.UTF_8));
    }

    private String fingerprint(String channel, String recipient) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(credentialKey.forAlgorithm("HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(("registered-ad-contact\n" + channel + "\n" + recipient)
                .getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "账号匹配暂不可用");
        }
    }

    private static ResponseStatusException invalidContact() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "注册联系方式无效");
    }
}
