package com.ecommerce.service;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.*;

@Component
public class PlatformClient {
    private static final Logger LOG = LoggerFactory.getLogger(PlatformClient.class);
    private static final String CONNECTION_STATUS = "/api/site/merchant-connection/status";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper;
    private final String base;
    private final String apiKey;
    private final String secret;
    private final PlatformConnection connection;

    public PlatformClient(ObjectMapper mapper, @Value("${PLATFORM_API_URL:http://127.0.0.1:8082}") String base,
                          @Value("${SITE_API_KEY:}") String apiKey, @Value("${SITE_API_SECRET:}") String secret,
                          PlatformConnection connection) {
        this.mapper = mapper;
        this.base = base.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.secret = secret;
        this.connection = connection;
    }

    public JsonNode call(String method, String path, Object payload) {
        var authorized = connection.credential();
        String requestKey = authorized == null ? apiKey : authorized.apiKey();
        String requestSecret = authorized == null ? secret : authorized.secret();
        if (requestKey.isBlank() || requestSecret.isBlank()) throw unavailable("请先在商城后台连接广告平台");
        return call(method, path, payload, requestKey, requestSecret);
    }

    public boolean hasActiveAuthorization() {
        var authorized = connection.credential();
        if (authorized == null) return false;
        try {
            var status = call("POST", CONNECTION_STATUS, Map.of(), authorized.apiKey(), authorized.secret());
            return status.path("active").asBoolean();
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.UNAUTHORIZED) return false;
            throw exception;
        }
    }

    private JsonNode call(String method, String path, Object payload, String requestKey, String requestSecret) {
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
            if (CONNECTION_STATUS.equals(path) && (response.statusCode() == 401 || response.statusCode() == 403)) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "商城需要重新授权");
            }
            if (response.statusCode() == 404) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "平台业务记录不存在");
            if (response.statusCode() == 400 || response.statusCode() == 409) {
                String message = "平台拒绝请求，请检查商品或广告状态";
                if (path.equals("/api/site/ads") || path.startsWith("/api/site/ads/")) {
                    var result = mapper.readTree(response.body());
                    if (result != null) message = result.path("message").asText(message);
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT, message);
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

