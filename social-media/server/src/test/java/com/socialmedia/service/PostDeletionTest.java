package com.socialmedia.service;

import com.socialmedia.dao.SocialDao;
import com.socialmedia.model.SocialModels.Account;
import com.socialmedia.model.SocialModels.User;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostDeletionTest {
    @Test void deleteEndpointRequiresAnAuthenticatedSession() {
        var rules = new com.socialmedia.interceptor.MvcInterceptors();
        var request = new org.springframework.mock.web.MockHttpServletRequest("DELETE", "/api/posts/19");
        var context = org.springframework.security.core.context.SecurityContextHolder.getContext();
        try {
            context.setAuthentication(null);
            var response = new org.springframework.mock.web.MockHttpServletResponse();
            assertEquals(false, org.springframework.test.util.ReflectionTestUtils.invokeMethod(rules, "authorize", request, response));
            assertEquals(401, response.getStatus());
            context.setAuthentication(org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated("owner", null, java.util.List.of()));
            assertEquals(true, org.springframework.test.util.ReflectionTestUtils.invokeMethod(rules, "authorize", request, new org.springframework.mock.web.MockHttpServletResponse()));
        } finally { org.springframework.security.core.context.SecurityContextHolder.clearContext(); }
    }

    @Test void deletionIsRestrictedToTheCurrentAccount() {
        var dao = mock(SocialDao.class);
        var service = new SocialService(dao, null, null);
        when(dao.account("owner")).thenReturn(new Account(new User(7, "owner", "本人", "", "MEMBER"), "hash"));
        when(dao.deletePost(7, 19)).thenReturn(true);
        assertDoesNotThrow(() -> service.deletePost("owner", 19));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.deletePost("owner", 20)).getStatusCode().value());
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.deletePost("missing", 19)).getStatusCode().value());
        verify(dao, never()).deletePost(0, 19);
    }

    @Test void archiveUpdateChecksOwnershipAndDoesNotDeleteRelatedData() {
        var db = mock(JdbcTemplate.class);
        var dao = new SocialDao(db);
        String sql = "UPDATE posts SET archived=true WHERE owner_id=? AND id=? AND NOT archived";
        when(db.update(sql, 7L, 19L)).thenReturn(1, 0);
        assertTrue(dao.deletePost(7, 19));
        assertFalse(dao.deletePost(7, 19));
        verify(db, times(2)).update(sql, 7L, 19L);
        verifyNoMoreInteractions(db);
    }
}
