package com.adplatform.service;

import com.adplatform.model.Member;
import java.sql.ResultSet;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProductConnectionTest {
    final JdbcTemplate db = mock(JdbcTemplate.class);
    final MemberService members = mock(MemberService.class);
    final SiteConnectionService service = new SiteConnectionService(db, members, null, null, null);

    Member member(String review) {
        var now = OffsetDateTime.now();
        return new Member(7, 9, "商家", "ADVERTISER", "商城", "http://localhost:3001", review, "ACTIVE",
            null, null, null, now, now);
    }

    @Test void unapprovedMerchantsCannotCheckOrRecoverConnection() {
        when(members.own("merchant")).thenReturn(member("PENDING"));
        assertThrows(ResponseStatusException.class, () -> service.productConnection("merchant"));
        verifyNoInteractions(db);
    }

    @Test void connectionStatesDistinguishAutomaticSetupRecoveryAndDisabledCredentials() throws Exception {
        when(members.own("merchant")).thenReturn(member("APPROVED"));
        for (var expected : new String[]{"CONNECTED", "SYNCING", "RECONNECT_REQUIRED", "CREDENTIAL_DISABLED"}) {
            var row = mock(ResultSet.class);
            when(row.getString("status")).thenReturn(expected.equals("CREDENTIAL_DISABLED") ? "DISABLED" : "ACTIVE");
            when(row.getBoolean("connected")).thenReturn(expected.equals("CONNECTED"));
            when(row.getBoolean("consent")).thenReturn(expected.equals("SYNCING"));
            doAnswer(call -> java.util.List.of(call.<RowMapper<String>>getArgument(1).mapRow(row, 0)))
                .when(db).query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<String>>any(), any(), any());
            var result = service.productConnection("merchant");
            assertEquals(expected, result.get("state"));
            assertEquals("http://localhost:3001/sync-products", result.get("authorizationUrl"));
        }
    }
}
