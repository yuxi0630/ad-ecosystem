package com.newsmedia.controller;

import com.newsmedia.interceptor.MvcInterceptors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class ReaderAccessRulesTest {
    @Test void readerRoutesRequireLoginButAreAvailableToSignedInReaders() {
        var rules = new MvcInterceptors();
        try {
            for (String[] route : new String[][]{{"GET", "/api/reader/profile"}, {"GET", "/api/reader/comments"},
                    {"PUT", "/api/reader/profile"}, {"DELETE", "/api/comments/9"},
                    {"GET", "/api/reader/likes"}, {"PUT", "/api/articles/3/like"}}) {
                var request = new MockHttpServletRequest(route[0], route[1]);
                SecurityContextHolder.clearContext();
                var denied = new MockHttpServletResponse();
                assertEquals(false, ReflectionTestUtils.invokeMethod(rules, "authorize", request, denied));
                assertEquals(401, denied.getStatus());
                SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated("reader", null, java.util.List.of()));
                assertEquals(true, ReflectionTestUtils.invokeMethod(rules, "authorize", request, new MockHttpServletResponse()));
            }
            assertEquals(false, ReflectionTestUtils.invokeMethod(rules, "authorize",
                new MockHttpServletRequest("GET", "/api/unknown"), new MockHttpServletResponse()));
        } finally { SecurityContextHolder.clearContext(); }
    }
}
