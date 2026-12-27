package com.socialmedia.service;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlatformClientStatusTest {
    @Test void invalidSiteCredentialsAreNotReportedAsPlatformOutage() throws Exception {
        for(int status:new int[]{401,403}) {
            var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.createContext("/api/site/identity/consent",exchange->{exchange.sendResponseHeaders(status,-1);exchange.close();});
            server.start();
            try {
                var connection=mock(com.adecosystem.connection.SiteConnection.class);
                when(connection.credential()).thenReturn(new com.adecosystem.connection.SiteConnection.Credential("test-site","local-test-secret"));
                var client=new PlatformClient(new ObjectMapper(),"http://127.0.0.1:"+server.getAddress().getPort(),"","",connection);
                var failure=assertThrows(ResponseStatusException.class,
                    ()->client.call("POST","/api/site/identity/consent",java.util.Map.of()));
                assertEquals(401,failure.getStatusCode().value());
                assertTrue(failure.getReason().contains("凭证"));
            } finally {server.stop(0);}
        }
    }
}
