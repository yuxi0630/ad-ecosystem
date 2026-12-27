package com.adecosystem.connection;

import java.net.URI;
import java.net.http.*;
import java.security.Principal;
import java.time.Duration;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.*;

public class MediaRegistrationAuthorization {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    private final SiteConnection connection;
    private final MediaConnectionAccess access;
    private final java.util.concurrent.ScheduledExecutorService pushRecovery = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(task -> {
        var thread = new Thread(task, "credential-push-recovery"); thread.setDaemon(true); return thread;
    });
    public MediaRegistrationAuthorization(JdbcTemplate db,ObjectMapper mapper,SiteConnection connection,MediaConnectionAccess access) {
        this.db=db; this.mapper=mapper; this.connection=connection; this.access=access;
    }

    public Map<String,Object> preview(UUID request,Principal principal) {
        var application=application(request);
        return Map.of("request",request,"username",application.path("username").asText(),
            "websiteName",application.path("websiteName").asText(),"websiteUrl",application.path("websiteUrl").asText(),
            "platformName","广告管理平台","isAdministrator",access.isAdministrator(principal),
            "signedIn",principal!=null,"administrator",principal==null?"":principal.getName(),
            "cancelUrl",connection.platformPublicUrl().resolve("/register").toString());
    }

    public Map<String,String> decide(UUID request,boolean approved,Principal principal) {
        access.requireAdministrator(principal);
        var application=application(request);
        UUID code=UUID.randomUUID();
        String connectionToken=UUID.randomUUID().toString();
        int saved=db.update("""
            INSERT INTO publisher_authorization_grants(code,request_id,username,origin,approved,administrator_id,connection_token,full_access)
            SELECT ?,?,?,?,?,u.id,?,true FROM users u JOIN website_administrators a ON a.user_id=u.id
            WHERE u.username=? AND u.login_enabled
            ON CONFLICT(request_id) DO UPDATE SET code=excluded.code,username=excluded.username,origin=excluded.origin,
            approved=excluded.approved,administrator_id=excluded.administrator_id,connection_token=excluded.connection_token,full_access=true,expires_at=now()+interval '2 minutes'
            """,code,request,application.path("username").asText(),origin(connection.siteUrl()),approved,connectionToken,principal.getName());
        if (saved!=1) throw reject("管理员权限已变更，请重新登录");
        return Map.of("returnUrl",connection.platformPublicUrl().resolve("/register/authorized").toString()+"?request="+request+"&code="+code);
    }

    @org.springframework.transaction.annotation.Transactional
    public Map<String,Object> exchange(UUID request,UUID code) {
        var grants=db.query("""
            DELETE FROM publisher_authorization_grants g USING website_administrators a,users u
            WHERE g.code=? AND g.request_id=? AND g.expires_at>now()
            AND a.user_id=g.administrator_id AND u.id=a.user_id AND u.login_enabled
            RETURNING g.username,g.origin,g.approved,g.connection_token,g.full_access,g.administrator_id
            """,(rs,row)->Map.<String,Object>of("request",request,"username",rs.getString(1),"origin",rs.getString(2),"approved",rs.getBoolean(3),"connectionToken",Objects.toString(rs.getString(4),""),"fullAccess",rs.getBoolean(5),"administratorId",rs.getLong(6)),code,request);
        if (grants.isEmpty()) throw reject("授权已过期或已使用，请重新申请");
        var grant=grants.getFirst();
        if(Boolean.TRUE.equals(grant.get("approved")) && Boolean.TRUE.equals(grant.get("fullAccess"))) {
            db.update("""
                INSERT INTO media_registration_consents(request_id,connection_token,administrator_id)
                VALUES (?,?,?) ON CONFLICT(request_id) DO NOTHING
                """, request,grant.get("connectionToken"),grant.get("administratorId"));
        }
        return grant;
    }

    protected JsonNode application(UUID request) {
        try {
            var call=HttpRequest.newBuilder(connection.platformApiUrl().resolve("/api/site/registration-authorizations/"+request))
                .timeout(Duration.ofSeconds(5)).GET().build();
            var response=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build().send(call,HttpResponse.BodyHandlers.ofByteArray());
            var reply=mapper.readTree(response.body());
            if (response.statusCode()!=200 || !"SUCCESS".equals(reply.path("code").asText())) throw reject("授权申请已过期，请返回广告平台重新申请");
            var data=reply.path("data");
            if (!origin(connection.siteUrl()).equals(origin(URI.create(data.path("websiteUrl").asText())))) throw reject("该申请不属于本站");
            return data;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); throw reject("授权请求被中断");
        } catch (java.io.IOException|tools.jackson.core.JacksonException|IllegalArgumentException error) {
            throw reject("无法读取授权申请，请稍后重试");
        }
    }

    private static String origin(URI uri) {
        try {
            String scheme=uri.getScheme().toLowerCase(Locale.ROOT);
            if (uri.getHost()==null || uri.getUserInfo()!=null || !(scheme.equals("http")||scheme.equals("https"))) throw new IllegalArgumentException();
            int port=uri.getPort();
            if ((scheme.equals("http")&&port==80)||(scheme.equals("https")&&port==443)) port=-1;
            return new URI(scheme,null,uri.getHost().toLowerCase(Locale.ROOT),port,null,null,null).toString();
        } catch (Exception error) {throw new IllegalArgumentException("Invalid site origin");}
    }
    private static ResponseStatusException reject(String message) {return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=60000)
    public void expire() {db.update("DELETE FROM publisher_authorization_grants WHERE expires_at<now()");}

    // One-time upgrade/recovery handshake at startup, never a credential polling loop.
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void enableCredentialPush() {
        var consents=db.query("""
            SELECT c.request_id,c.connection_token FROM media_registration_consents c
            JOIN website_administrators a ON a.user_id=c.administrator_id
            JOIN users u ON u.id=a.user_id WHERE u.login_enabled
            AND NOT EXISTS(SELECT 1 FROM media_registration_consents newer
                WHERE newer.administrator_id=c.administrator_id AND newer.authorized_at>c.authorized_at)
            """,(rs,row)->Map.entry(rs.getObject(1,UUID.class),rs.getString(2)));
        for(var consent:consents) {
            registerPush(consent);
        }
    }

    private void registerPush(Map.Entry<UUID,String> consent) {
            try {
                var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
                var body=Map.<String,Object>of("request",consent.getKey(),"token",consent.getValue());
                var read=HttpRequest.newBuilder(connection.platformApiUrl().resolve("/api/site/registration-connection/enable-push"))
                    .timeout(Duration.ofSeconds(5)).header("Content-Type","application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body))).build();
                var response = client.send(read,HttpResponse.BodyHandlers.discarding());
                if (response.statusCode() >= 500) retryPushRegistration(consent);
            } catch(InterruptedException error) {Thread.currentThread().interrupt();return;}
            catch(java.io.IOException|tools.jackson.core.JacksonException|IllegalArgumentException error) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Credential push recovery registration failed: {}",error.getClass().getSimpleName());
                retryPushRegistration(consent);
            }
    }

    private void retryPushRegistration(Map.Entry<UUID,String> consent) {
        if (!pushRecovery.isShutdown()) pushRecovery.schedule(() -> registerPush(consent), 30, java.util.concurrent.TimeUnit.SECONDS);
    }

    @jakarta.annotation.PreDestroy public void stopPushRecovery() { pushRecovery.shutdownNow(); }

    @org.springframework.transaction.annotation.Transactional(rollbackFor=java.io.IOException.class)
    public synchronized void receive(MediaRegistrationController.CredentialDelivery delivery) throws java.io.IOException {
        var rows = db.query("""
            SELECT c.connection_token,c.credential_version FROM media_registration_consents c
            JOIN website_administrators a ON a.user_id=c.administrator_id
            JOIN users u ON u.id=a.user_id WHERE c.request_id=? AND u.login_enabled
            AND NOT EXISTS(SELECT 1 FROM media_registration_consents newer
                WHERE newer.administrator_id=c.administrator_id AND newer.authorized_at>c.authorized_at)
            FOR UPDATE OF c
            """, (rs, row) -> new Consent(rs.getString(1), rs.getTimestamp(2)), delivery.request());
        if (rows.isEmpty() || !java.security.MessageDigest.isEqual(
                rows.getFirst().token().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                delivery.token().getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "站点授权不存在或已撤销");
        }
        var previous = rows.getFirst().version();
        if (previous != null && delivery.version().isBefore(previous.toInstant())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "凭证推送版本已过期");
        }
        connection.acceptCredential(delivery.apiKey(), delivery.apiSecret());
        db.update("UPDATE media_registration_consents SET credential_version=? WHERE request_id=?",
            java.sql.Timestamp.from(delivery.version()), delivery.request());
    }

    private record Consent(String token, java.sql.Timestamp version) {}
}
