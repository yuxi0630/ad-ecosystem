package com.adplatform.service;

import com.adplatform.dao.AccountDao;
import com.adplatform.dao.MemberDao;
import com.adplatform.dto.Requests.Registration;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

/** Registration is completed only after consent from an independently authenticated site administrator. */
@Service
public class PublisherRegistrationService {
    private static final String SESSION_REQUEST = PublisherRegistrationService.class.getName();
    private final JdbcTemplate db;
    private final AccountDao accounts;
    private final MemberDao members;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper;
    private final Map<String, URI> sites;
    private final String shopOrigin;
    private CredentialIssuer issuer;

    @org.springframework.beans.factory.annotation.Autowired
    void setIssuer(CredentialIssuer issuer) { this.issuer = issuer; }

    public URI siteApi(String origin) {
        var api = sites.get(origin);
        if (api == null) throw reject("该网站的授权接入已停用");
        return api;
    }

    public PublisherRegistrationService(JdbcTemplate db, AccountDao accounts, MemberDao members, PasswordEncoder encoder,
            ObjectMapper mapper,
            @Value("${NEWS_MEDIA_PUBLIC_URL:http://localhost:3003}") String news,
            @Value("${NEWS_MEDIA_API_URL:http://127.0.0.1:8083}") URI newsApi,
            @Value("${SOCIAL_MEDIA_PUBLIC_URL:http://localhost:3004}") String social,
            @Value("${SOCIAL_MEDIA_API_URL:http://127.0.0.1:8084}") URI socialApi, @Value("${ECOMMERCE_PUBLIC_URL:http://localhost:3001}") String shop, @Value("${ECOMMERCE_API_URL:http://127.0.0.1:8081}") URI shopApi) {
        this.db=db; this.accounts=accounts; this.members=members; this.encoder=encoder; this.mapper=mapper;
        this.sites=Map.of(PublisherOwnershipService.origin(news),newsApi,PublisherOwnershipService.origin(social),socialApi,PublisherOwnershipService.origin(shop),shopApi);
        this.shopOrigin=PublisherOwnershipService.origin(shop);
    }

    @Transactional
    public Map<String,String> start(Registration input, HttpSession session) {
        if (!Set.of("PUBLISHER","ADVERTISER").contains(input.role())) throw reject("请选择有效合作身份");
        if (input.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72) throw reject("密码最多72字节");
        String origin=PublisherOwnershipService.origin(input.application().websiteUrl());
        if (!sites.containsKey(origin) || ("ADVERTISER".equals(input.role()) != shopOrigin.equals(origin))) throw reject("该网站尚未开通管理员授权接入");
        if (accounts.account(input.username())!=null) throw reject("用户名已存在");
        if (Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM publisher_site_owners WHERE origin=?)",Boolean.class,origin))) {
            throw reject("该网站已绑定平台账号，请使用原账号登录");
        }
        UUID request=UUID.randomUUID();
        db.update("""
            INSERT INTO publisher_registration_requests(id,username,password_hash,website_name,website_url,origin,role)
            VALUES (?,?,?,?,?,?,?)
            """,request,input.username(),encoder.encode(input.password()),input.application().websiteName(),input.application().websiteUrl(),origin,input.role());
        session.setAttribute(SESSION_REQUEST,request);
        return Map.of("authorizationUrl",origin+"/publisher-authorization?request="+request);
    }

    public Map<String,Object> preview(UUID request) {
        var rows=db.query("""
            SELECT username,website_name,website_url,expires_at FROM publisher_registration_requests
            WHERE id=? AND status='PENDING' AND expires_at>now()
            """,(rs,row)->Map.<String,Object>of("username",rs.getString(1),"websiteName",rs.getString(2),
                "websiteUrl",rs.getString(3),"expiresAt",rs.getTimestamp(4).toInstant().toString()),request);
        if (rows.isEmpty()) throw reject("授权申请已过期或已处理，请返回广告平台重新申请");
        return rows.getFirst();
    }

    @Transactional
    public Map<String,Boolean> complete(UUID request, UUID code, HttpSession session) {
        if (!request.equals(session.getAttribute(SESSION_REQUEST))) throw reject("请在发起注册的浏览器中完成授权");
        var rows=db.query("SELECT * FROM publisher_registration_requests WHERE id=? AND expires_at>now() FOR UPDATE",
            (rs,row)->new Pending(rs.getString("username"),rs.getString("password_hash"),rs.getString("website_name"),
                rs.getString("website_url"),rs.getString("origin"),rs.getString("status"),rs.getString("role")),request);
        if (rows.isEmpty()) throw reject("注册授权已过期，请重新申请");
        Pending pending=rows.getFirst();
        if (!pending.status().equals("PENDING")) return Map.of("authorized",pending.status().equals("COMPLETED"));
        URI api=sites.get(pending.origin());
        if (api==null) throw reject("该网站的授权接入已停用");
        var grant=redeem(api,request,code);
        if (!request.toString().equals(grant.path("request").asText())
                || !pending.username().equals(grant.path("username").asText())
                || !pending.origin().equals(grant.path("origin").asText())) throw reject("网站授权信息不匹配");
        boolean approved=grant.path("approved").asBoolean(false);
        if (approved) {
            if (!grant.path("fullAccess").asBoolean(false) || grant.path("connectionToken").asText().length()!=36) throw reject("请重新确认完整的网站及广告服务授权");
            long account=accounts.createAccount(pending.username(),pending.hash(),pending.role());
            members.createMember(account,pending.role(),new com.adplatform.dto.Requests.Application(pending.name(),pending.url()));
            long member=members.own(account).id();
            db.update("INSERT INTO publisher_site_owners(origin,member_id) VALUES (?,?)",pending.origin(),member);
            db.update("INSERT INTO publisher_registration_consents(request_id,member_id,origin,token_hash,token_ciphertext) VALUES (?,?,?,?,?)",
                request,member,pending.origin(),encoder.encode(grant.path("connectionToken").asText()),issuer.encrypt(grant.path("connectionToken").asText()));
        }
        db.update("UPDATE publisher_registration_requests SET status=?,password_hash=NULL WHERE id=?",approved?"COMPLETED":"DENIED",request);
        return Map.of("authorized",approved);
    }

    protected tools.jackson.databind.JsonNode redeem(URI api,UUID request,UUID code) {
        try {
            var body=mapper.writeValueAsBytes(Map.of("request",request,"code",code));
            var call=HttpRequest.newBuilder(api.resolve("/api/publisher-authorization/exchange"))
                .timeout(Duration.ofSeconds(5)).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
            var response=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build().send(call,HttpResponse.BodyHandlers.ofByteArray());
            var reply=mapper.readTree(response.body());
            if (response.statusCode()!=200 || !"SUCCESS".equals(reply.path("code").asText())) throw reject("网站授权已失效，请重新申请");
            return reply.path("data");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt(); throw reject("授权验证被中断，请重新申请");
        } catch (java.io.IOException|tools.jackson.core.JacksonException error) {
            throw reject("暂时无法验证网站授权，请稍后重试");
        }
    }

    @Scheduled(fixedDelay=60000)
    public void expire() { db.update("DELETE FROM publisher_registration_requests WHERE expires_at<now()"); }
    private record Pending(String username,String hash,String name,String url,String origin,String status,String role) {}
    private static ResponseStatusException reject(String message) {return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
}
