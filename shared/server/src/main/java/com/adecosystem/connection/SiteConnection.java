package com.adecosystem.connection;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public class SiteConnection {
    private static final Logger LOG = LoggerFactory.getLogger(SiteConnection.class);
    private static final String PENDING = SiteConnection.class.getName();
    private static final SecureRandom RANDOM = new SecureRandom();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper;
    private final URI site;
    private final URI platformPublic;
    private final URI platformApi;
    private final String callbackPath;
    private final String returnPath;
    private final Path credentialFile;

    public SiteConnection(ObjectMapper mapper, URI site, URI platformPublic, URI platformApi,
                          String application, String connectionOwner, String databaseUrl,
                          String callbackPath, String returnPath) {
        this.mapper = mapper;
        this.site = site;
        this.platformPublic = platformPublic;
        this.platformApi = platformApi;
        this.callbackPath = callbackPath;
        this.returnPath = returnPath;
        String namespace = HexFormat.of().formatHex(hash(site + "\n" + platformApi + "\n" + connectionOwner + "\n" + databaseUrl));
        this.credentialFile = Path.of(System.getProperty("user.home"), ".ad-ecosystem", application, namespace + ".key");
    }

    private record Pending(String state, String verifier, Instant expires, Long productId) {}

    public record Credential(String apiKey, String secret) {
        @Override
        public String toString() { return "Credential[redacted]"; }
    }

    public String start(HttpSession session, Long productId) {
        if (!secure(site) || !secure(platformPublic) || !secure(platformApi)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "连接广告平台需要 HTTPS 或本机开发地址");
        }
        var pending = new Pending(token(), token(), Instant.now().plus(Duration.ofMinutes(10)), productId);
        session.setAttribute(PENDING, pending);
        return UriComponentsBuilder.fromUri(platformPublic.resolve("/connect"))
            .queryParam("callback", callback())
            .queryParam("state", pending.state())
            .queryParam("challenge", Base64.getUrlEncoder().withoutPadding().encodeToString(hash(pending.verifier())))
            .build().encode().toUriString();
    }

    public URI complete(HttpSession session, UUID code, String state) {
        Pending pending;
        synchronized (org.springframework.web.util.WebUtils.getSessionMutex(session)) {
            pending = (Pending) session.getAttribute(PENDING);
            if (pending == null || !pending.expires().isAfter(Instant.now()) || !pending.state().equals(state)) {
                return result("invalid");
            }
            session.removeAttribute(PENDING);
        }
        try {
            var request = HttpRequest.newBuilder(platformApi.resolve("/api/site/merchant-connection/exchange"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(
                    Map.of("code", code, "callback", callback(), "verifier", pending.verifier())))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) return result("failed");
            var reply = mapper.readTree(response.body());
            var data = reply.path("data");
            String key = data.path("apiKey").asText("");
            String secret = data.path("apiSecret").asText("");
            if (!"SUCCESS".equals(reply.path("code").asText()) || !valid(key, secret)) return result("failed");
            save(key, secret);
            return pending.productId() == null ? result("connected")
                : site.resolve(returnPath + "?adConnection=connected&adProduct=" + pending.productId());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (IOException | JacksonException exception) {
            LOG.warn("Ad platform connection could not be completed: {}", exception.getClass().getSimpleName());
        }
        return result("failed");
    }

    public Credential credential() {
        if (Files.notExists(credentialFile)) return null;
        var properties = new Properties();
        try (var input = Files.newInputStream(credentialFile)) {
            properties.load(input);
            String key = properties.getProperty("apiKey", "");
            String secret = properties.getProperty("apiSecret", "");
            if (valid(key, secret)) return new Credential(key, secret);
        } catch (IOException | IllegalArgumentException exception) {
            LOG.warn("Stored ad platform credential could not be read: {}", exception.getClass().getSimpleName());
        }
        return null;
    }

    private void save(String key, String secret) throws IOException {
        Path directory = Files.createDirectories(credentialFile.getParent());
        Path temporary = Files.getFileStore(directory).supportsFileAttributeView("posix")
            ? Files.createTempFile(directory, "connection-", ".key",
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
            : Files.createTempFile(directory, "connection-", ".key");
        try {
            var values = new Properties();
            values.setProperty("apiKey", key);
            values.setProperty("apiSecret", secret);
            try (var output = Files.newOutputStream(temporary)) {
                values.store(output, null);
            }
            Files.move(temporary, credentialFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            credentialChanged();
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public void acceptCredential(String key,String secret) throws IOException {
        if (!valid(key,secret)) throw new IllegalArgumentException("Invalid credential");
        var current=credential();
        if(current==null || !current.apiKey().equals(key) || !current.secret().equals(secret)) save(key,secret);
        else credentialChanged();
    }

    protected void credentialChanged() {}

    private String callback() { return site.resolve(callbackPath).toString(); }
    public URI siteUrl() { return site; }
    public URI platformPublicUrl() { return platformPublic; }
    public URI platformApiUrl() { return platformApi; }
    private URI result(String status) { return site.resolve(returnPath + "?adConnection=" + status); }

    private static boolean secure(URI uri) {
        if (uri.getHost() == null || uri.getUserInfo() != null) return false;
        if ("https".equalsIgnoreCase(uri.getScheme())) return true;
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        return "http".equalsIgnoreCase(uri.getScheme()) && (host.equals("localhost")
            || host.endsWith(".localhost") || host.equals("127.0.0.1") || host.equals("[::1]"));
    }

    private static boolean valid(String key, String secret) {
        return key.matches("[A-Za-z0-9_-]{43}") && secret.matches("[A-Za-z0-9_-]{43}");
    }

    private static String token() {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private static byte[] hash(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
