package com.adecosystem.media.service;

import com.adecosystem.connection.SiteConnection;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.*;

public class PlatformClient {
    private static final Logger LOG = LoggerFactory.getLogger(PlatformClient.class);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper;
    private final String base;
    private final String apiKey;
    private final String secret;
    private final SiteConnection connection;

    public PlatformClient(ObjectMapper mapper, String base,
                          String apiKey, String secret,
                          SiteConnection connection) {
        this.mapper = mapper;
        this.base = base.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.secret = secret;
        this.connection = connection;
    }

    public boolean configured() {
        return connection.credential() != null || (!apiKey.isBlank() && !secret.isBlank());
    }

    public String contactPublicationTarget() {
        var credential=connection.credential();
        return credential==null ? apiKey : credential.apiKey();
    }

    public JsonNode call(String method, String path, Object payload) {
        var authorized = connection.credential();
        String requestKey = authorized == null ? apiKey : authorized.apiKey();
        String requestSecret = authorized == null ? secret : authorized.secret();
        if (requestKey.isBlank() || requestSecret.isBlank()) throw unavailable("请先授权连接广告平台");
        String trace = MDC.get("traceId");
        if (trace == null) trace = UUID.randomUUID().toString();
        try {
            byte[] body = payload == null ? new byte[0] : mapper.writeValueAsBytes(payload);
            String timestamp = Long.toString(Instant.now().getEpochSecond());
            String nonce = UUID.randomUUID().toString();
            var hex = HexFormat.of();
            var hash = MessageDigest.getInstance("SHA-256").digest(body);
            String canonical = String.join("\n", method, path, timestamp, nonce, trace, hex.formatHex(hash));
            var signer = Mac.getInstance("HmacSHA256");
            signer.init(new SecretKeySpec(requestSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signature = hex.formatHex(signer.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
            var request = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(4)).header("Content-Type", "application/json")
                .header("X-Api-Key", requestKey).header("X-Site-Timestamp", timestamp).header("X-Site-Nonce", nonce)
                .header("X-Site-Signature", signature).header("X-Trace-Id", trace)
                .method(method, HttpRequest.BodyPublishers.ofByteArray(body)).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            LOG.info("platform request method={} route={} status={}", method, path, response.statusCode());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "站点接入凭证无效或已停用，请重新连接广告平台");
            }
            if (response.statusCode() == 404) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "平台业务记录不存在");
            if (response.statusCode() == 400 || response.statusCode() == 409) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "平台拒绝请求，请检查商品或广告状态");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) throw unavailable("广告平台暂不可用");
            var reply = mapper.readTree(response.body());
            if (!"SUCCESS".equals(reply.path("code").asText())) throw unavailable("广告平台响应异常");
            return reply.path("data");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable("广告平台请求被中断");
        } catch (java.io.IOException | GeneralSecurityException | IllegalArgumentException | tools.jackson.core.JacksonException e) {
            LOG.warn("platform request failed method={} route={} type={}", method, path, e.getClass().getSimpleName());
            throw unavailable("广告平台暂不可用");
        }
    }

    private static ResponseStatusException unavailable(String reason) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, reason);
    }
}
