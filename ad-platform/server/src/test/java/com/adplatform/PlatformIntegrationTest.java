package com.adplatform;

import static org.junit.jupiter.api.Assertions.*;

import java.net.*;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

/** Runs only against an explicitly configured, disposable PostgreSQL database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(
  named = "AD_PLATFORM_INTEGRATION",
  matches = "true"
)
class PlatformIntegrationTest {

  @Value("${local.server.port}")
  int port;

  final ObjectMapper json = new ObjectMapper();

  class Client {

    final HttpClient http = HttpClient.newBuilder()
      .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
      .build();
    String token, header;

    HttpResponse<String> call(
      String method,
      String path,
      Object body,
      boolean csrf
    ) throws Exception {
      if (csrf && token == null) {
        var r = call("GET", "/auth/csrf", null, false);
        var value = map(r);
        token = value.get("token").toString();
        header = value.get("headerName").toString();
      }
      var b = HttpRequest.newBuilder(
        URI.create("http://127.0.0.1:" + port + "/api" + path)
      ).header("Content-Type", "application/json");
      if (csrf) b.header(header, token);
      var r = http.send(
        b
          .method(
            method,
            body == null
              ? HttpRequest.BodyPublishers.noBody()
              : HttpRequest.BodyPublishers.ofString(
                  json.writeValueAsString(body)
                )
          )
          .build(),
        HttpResponse.BodyHandlers.ofString()
      );
      if (
        r.statusCode() == 401 ||
        path.equals("/auth/login") ||
        path.equals("/auth/logout")
      ) token = null;
      return r;
    }

    void login(String name) throws Exception {
      assertEquals(
        200,
        call(
          "POST",
          "/auth/login",
          Map.of("username", name, "password", "IntegrationPass_123"),
          true
        ).statusCode()
      );
    }
  }

  @SuppressWarnings("unchecked")
  Map<String, Object> map(HttpResponse<String> r) {
    return json.readValue(r.body(), Map.class);
  }

  Map<String, String> application() {
    return Map.of(
      "memberName",
      "Integration company",
      "websiteName",
      "Integration site",
      "websiteUrl",
      "https://example.com",
      "contactName",
      "Tester",
      "contactInfo",
      "test@example.com"
    );
  }

  @Test
  void lifecycleAndAuthorization() throws Exception {
    var anon = new Client();
    assertEquals(401, anon.call("GET", "/auth/me", null, false).statusCode());
    String suffix = UUID.randomUUID().toString().replace("-", "");
    String name = "ad_" + suffix,
      other = "pub_" + suffix;
    var registration = Map.of(
      "username",
      name,
      "password",
      "IntegrationPass_123",
      "role",
      "ADVERTISER",
      "application",
      application()
    );
    assertEquals(
      403,
      anon.call("POST", "/auth/register", registration, false).statusCode()
    );
    assertEquals(
      201,
      anon.call("POST", "/auth/register", registration, true).statusCode()
    );
    assertEquals(
      409,
      anon.call("POST", "/auth/register", registration, true).statusCode()
    );
    assertEquals(
      400,
      anon
        .call(
          "POST",
          "/auth/register",
          Map.of(
            "username",
            "evil_" + suffix,
            "password",
            "IntegrationPass_123",
            "role",
            "ADMIN",
            "application",
            application()
          ),
          true
        )
        .statusCode()
    );
    assertEquals(
      401,
      anon
        .call(
          "POST",
          "/auth/login",
          Map.of("username", name, "password", "wrong"),
          true
        )
        .statusCode()
    );
    var member = new Client();
    member.login(name);
    assertEquals(200, member.call("GET", "/auth/me", null, false).statusCode());
    assertEquals(
      403,
      member.call("GET", "/admin/members", null, false).statusCode()
    );
    var own = map(member.call("GET", "/member/me", null, false));
    String id = own.get("id").toString();
    assertEquals("PENDING", own.get("review_status"));
    assertEquals(
      403,
      member.call("GET", "/business/future", null, false).statusCode()
    );
    assertEquals(
      409,
      member.call("PUT", "/member/me", application(), true).statusCode()
    );
    var publisher = new Client();
    assertEquals(
      201,
      publisher
        .call(
          "POST",
          "/auth/register",
          Map.of(
            "username",
            other,
            "password",
            "IntegrationPass_123",
            "role",
            "PUBLISHER",
            "application",
            application()
          ),
          true
        )
        .statusCode()
    );
    publisher.login(other);
    assertNotEquals(
      id,
      map(publisher.call("GET", "/member/me", null, false))
        .get("id")
        .toString()
    );
    assertEquals(
      403,
      publisher.call("GET", "/admin/members/" + id, null, false).statusCode()
    );
    assertEquals(
      404,
      publisher.call("GET", "/member/" + id, null, false).statusCode()
    );
    var admin = new Client();
    admin.login("integration_admin");
    String path = "/admin/members/" + id;
    assertEquals(
      409,
      admin.call("POST", path + "/credentials", null, true).statusCode()
    );
    assertEquals(
      409,
      admin
        .call(
          "POST",
          path + "/reviews",
          Map.of("result", "REJECTED", "reason", " "),
          true
        )
        .statusCode()
    );
    assertEquals(
      200,
      admin
        .call(
          "POST",
          path + "/reviews",
          Map.of("result", "REJECTED", "reason", "请完善信息"),
          true
        )
        .statusCode()
    );
    assertEquals(
      "请完善信息",
      map(member.call("GET", "/member/me", null, false)).get("rejection_reason")
    );
    assertEquals(
      200,
      member.call("PUT", "/member/me", application(), true).statusCode()
    );
    assertEquals(
      200,
      admin
        .call("POST", path + "/reviews", Map.of("result", "APPROVED"), true)
        .statusCode()
    );
    assertEquals(
      409,
      admin
        .call("POST", path + "/reviews", Map.of("result", "APPROVED"), true)
        .statusCode()
    );
    var first = map(admin.call("POST", path + "/credentials", null, true));
    var second = map(admin.call("POST", path + "/credentials", null, true));
    assertNotEquals(first.get("apiSecret"), second.get("apiSecret"));
    assertEquals(first.get("siteId"), second.get("siteId"));
    String detail = admin.call("GET", path, null, false).body();
    assertFalse(detail.contains(first.get("apiSecret").toString()));
    assertFalse(detail.contains(second.get("apiSecret").toString()));
    assertFalse(detail.contains("secret_ciphertext"));
    assertEquals(
      200,
      admin
        .call("PUT", path + "/status", Map.of("status", "DISABLED"), true)
        .statusCode()
    );
    assertEquals(
      "DISABLED",
      (
        (Map<?, ?>) map(admin.call("GET", path, null, false)).get("credential")
      ).get("status")
    );
    assertEquals(
      403,
      member.call("GET", "/business/future", null, false).statusCode()
    );
    assertEquals(
      200,
      admin
        .call("PUT", path + "/status", Map.of("status", "ACTIVE"), true)
        .statusCode()
    );
    assertEquals(
      "DISABLED",
      (
        (Map<?, ?>) map(admin.call("GET", path, null, false)).get("credential")
      ).get("status")
    );
    assertEquals(
      200,
      admin
        .call(
          "PUT",
          path + "/account-status",
          Map.of("status", "DISABLED"),
          true
        )
        .statusCode()
    );
    assertEquals(401, member.call("GET", "/auth/me", null, false).statusCode());
    assertEquals(
      401,
      member
        .call(
          "POST",
          "/auth/login",
          Map.of("username", name, "password", "IntegrationPass_123"),
          true
        )
        .statusCode()
    );
    assertEquals(
      204,
      publisher.call("POST", "/auth/logout", null, true).statusCode()
    );
    assertEquals(
      401,
      publisher.call("GET", "/auth/me", null, false).statusCode()
    );
  }
}
