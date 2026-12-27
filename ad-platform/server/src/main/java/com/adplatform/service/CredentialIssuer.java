package com.adplatform.service;

import com.adplatform.dao.CredentialDao;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CredentialIssuer {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final CredentialDao dao;
    private final PlatformCredentialKey encryptionKey;
    private org.springframework.context.ApplicationEventPublisher events;
    public record Issued(long memberId) {}

    @org.springframework.beans.factory.annotation.Autowired
    void setEvents(org.springframework.context.ApplicationEventPublisher events) { this.events = events; }

    public CredentialIssuer(CredentialDao dao, PlatformCredentialKey encryptionKey) {
        this.dao = dao;
        this.encryptionKey = encryptionKey;
    }

    public void issue(long memberId) {
        var existing = dao.credential(memberId);
        UUID siteId = existing == null ? UUID.randomUUID() : existing.siteId();
        String apiKey = randomToken();
        String secret = randomToken();
        dao.credential(memberId, siteId, apiKey, encrypt(secret));
        if (events != null) events.publishEvent(new Issued(memberId));
    }

    public byte[] decrypt(String ciphertext) throws GeneralSecurityException {
        String[] parts = ciphertext.split(":", 2);
        var base64 = Base64.getDecoder();
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey.forAlgorithm("AES"), new GCMParameterSpec(128, base64.decode(parts[0])));
        return cipher.doFinal(base64.decode(parts[1]));
    }

    public String encrypt(String secret) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey.forAlgorithm("AES"), new GCMParameterSpec(128, iv));
            var base64 = Base64.getEncoder();
            return base64.encodeToString(iv) + ":" + base64.encodeToString(cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "暂时无法加密站点凭证", e);
        }
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

