package com.adplatform.service;

import com.adplatform.dao.SiteAuthenticationDao;
import com.adplatform.model.SignedSite;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SiteAuthentication {
    private static final Logger LOG = LoggerFactory.getLogger(SiteAuthentication.class);
    private static final long WINDOW = 300;

    private final SiteAuthenticationDao dao;
    private final CredentialIssuer issuer;

    public SiteAuthentication(SiteAuthenticationDao dao, CredentialIssuer issuer) {
        this.dao = dao;
        this.issuer = issuer;
    }

    public SignedSite verify(HttpServletRequest request, byte[] body) {
        String key = header(request, "X-Api-Key", "[A-Za-z0-9_-]{43}");
        String time = header(request, "X-Site-Timestamp", "[0-9]{10}");
        String nonce = header(request, "X-Site-Nonce", "[0-9a-f-]{36}");
        String signature = header(request, "X-Site-Signature", "[0-9a-f]{64}");
        String trace = header(request, "X-Trace-Id", "[0-9a-f-]{36}");
        if (request.getQueryString() != null) throw denied("unexpected_query");
        long now = Instant.now().getEpochSecond();
        long signedAt = Long.parseLong(time);
        if (Math.abs(signedAt - now) > WINDOW) throw denied("expired");
        UUID nonceId;
        try {
            nonceId = UUID.fromString(nonce);
            if (!nonceId.toString().equals(nonce) || !UUID.fromString(trace).toString().equals(trace)) {
                throw denied("invalid_header");
            }
        } catch (IllegalArgumentException e) {
            throw denied("invalid_header");
        }
        var record = dao.find(key);
        if (record == null) throw denied("inactive_or_unknown");
        try {
            var hash = MessageDigest.getInstance("SHA-256").digest(body);
            String canonical = String.join("\n", request.getMethod(), request.getRequestURI(), time, nonce, trace,
                                           HexFormat.of().formatHex(hash));
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(issuer.decrypt(record.ciphertext()), "HmacSHA256"));
            if (!MessageDigest.isEqual(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)),
                                       HexFormat.of().parseHex(signature))) {
                throw denied("invalid_signature");
            }
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            LOG.error("site credential validation unavailable type={}", e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "站点认证暂不可用");
        }
        if (!dao.claim(record.site().siteId(), nonceId, OffsetDateTime.ofInstant(
                Instant.ofEpochSecond(signedAt + WINDOW + 1), ZoneOffset.UTC))) {
            throw denied("replay");
        }
        MDC.put("traceId", trace);
        return record.site();
    }

    private static String header(HttpServletRequest request, String name, String regex) {
        String value = request.getHeader(name);
        if (value == null || !value.matches(regex)) throw denied("invalid_header");
        return value;
    }

    private static ResponseStatusException denied(String reason) {
        LOG.warn("site authentication result=rejected reason={}", reason);
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "站点签名无效或已失效");
    }
}

