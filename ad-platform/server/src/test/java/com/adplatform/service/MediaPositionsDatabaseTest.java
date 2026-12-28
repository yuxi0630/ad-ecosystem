package com.adplatform.service;

import com.adplatform.dao.DeliveryDao;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="RUN_POSITION_DB_TEST",matches="true")
class MediaPositionsDatabaseTest {
    @Test void authorizedPullUpdatesRealInventoryAndPreservesSlotIdentity() throws Exception {
        String schema="positions_test_"+UUID.randomUUID().toString().replace("-","");
        String url="jdbc:postgresql://"+System.getenv("AD_PLATFORM_DB_HOST")+":"+System.getenv("AD_PLATFORM_DB_PORT")+"/"+System.getenv("AD_PLATFORM_DB_NAME");
        String user=System.getenv("AD_PLATFORM_DB_USERNAME"),password=System.getenv("AD_PLATFORM_DB_PASSWORD");
        var mapper=new ObjectMapper();
        var version=new AtomicLong(1);
        var state=new AtomicReference<>("ACTIVE");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        UUID grant=UUID.randomUUID();
        server.createContext("/api/publisher-authorization/positions",exchange -> {
            var request=mapper.readTree(exchange.getRequestBody().readAllBytes());
            boolean authorized=grant.toString().equals(request.path("request").asText()) && "token".equals(request.path("token").asText()) && "key".equals(request.path("apiKey").asText());
            byte[] response=mapper.writeValueAsBytes(Map.of("code","SUCCESS","data",Map.of("version",version.get(),"positions",List.of(Map.of(
                "positionCode","home-hero","name","媒体首页","mountPoint","banner","format","横幅","size","960×240","status",state.get())))));
            exchange.sendResponseHeaders(authorized?200:403,response.length); exchange.getResponseBody().write(response);exchange.close();
        });
        server.start();
        try(var control=DriverManager.getConnection(url,user,password);var command=control.createStatement()) {
            command.execute("CREATE SCHEMA "+schema);
            try {
                var source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);
                var db=new JdbcTemplate(source);
                var ddl=Files.readString(Path.of("src/main/resources/schema.sql"));db.execute(ddl);db.execute(ddl);
                UUID site=UUID.randomUUID();
                db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(1,'media','unused','PUBLISHER')");
                db.update("INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url,review_status) VALUES(1,1,'media','PUBLISHER','media','https://media.example','APPROVED')");
                db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(1,?,'key','unused','ACTIVE')",site);
                db.update("INSERT INTO publisher_connections(member_id,api_key) VALUES(1,'key')");
                db.update("INSERT INTO publisher_registration_consents(request_id,member_id,origin,token_hash,token_ciphertext) VALUES(?,1,'https://media.example','unused','encrypted')",grant);
                var registration=mock(PublisherRegistrationService.class);
                when(registration.siteApi("https://media.example")).thenReturn(URI.create("http://127.0.0.1:"+server.getAddress().getPort()));
                var issuer=mock(CredentialIssuer.class);when(issuer.decrypt("encrypted")).thenReturn("token".getBytes(StandardCharsets.UTF_8));
                var catalog=new MediaPositionService(db,registration,issuer,mapper,new DataSourceTransactionManager(source));
                assertEquals("home-hero",catalog.positions(site).getFirst().positionCode());
                var dao=new DeliveryDao(db);
                long id=dao.insertSlot(site,"home-hero","测试位","横幅","728×90","ACTIVE");
                catalog.refresh(site);
                assertEquals("960×240",dao.activeSlot(site,id).size());
                assertEquals("媒体首页",dao.slot(id).positionName());
                assertNull(dao.activeSlot(UUID.randomUUID(),id));
                state.set("DISABLED");version.incrementAndGet();catalog.refresh(site);
                assertNull(dao.activeSlot(site,id));assertEquals("ACTIVE",dao.slot(id).status());
                state.set("ACTIVE");version.incrementAndGet();catalog.refresh(site);
                assertEquals(id,dao.activeSlot(site,id).id());
                state.set("DISABLED");version.set(1);catalog.refresh(site);
                assertNotNull(dao.activeSlot(site,id)); // Out-of-order responses cannot restore old state.
                db.update("UPDATE media_position_snapshots SET synced_at=now()-interval '6 minutes'");
                assertNull(dao.activeSlot(site,id));
                db.update("UPDATE publisher_registration_consents SET positions_allowed=false");
                assertThrows(ResponseStatusException.class,()->catalog.refresh(site));
            } finally { command.execute("DROP SCHEMA "+schema+" CASCADE"); }
        } finally { server.stop(0); }
    }
}
