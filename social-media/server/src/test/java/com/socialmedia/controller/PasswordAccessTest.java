package com.socialmedia.controller;

import com.socialmedia.interceptor.MvcInterceptors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class PasswordAccessTest {
    @Test void passwordChangeRequiresLoginAndOnlyAllowsPut() {
        var rules = new MvcInterceptors();
        try {
            var request = new MockHttpServletRequest("PUT", "/api/account/password");
            SecurityContextHolder.clearContext();
            var denied = new MockHttpServletResponse();
            assertEquals(false, ReflectionTestUtils.invokeMethod(rules, "authorize", request, denied));
            assertEquals(401, denied.getStatus());
            SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("member", null, java.util.List.of()));
            assertEquals(true, ReflectionTestUtils.invokeMethod(rules, "authorize", request, new MockHttpServletResponse()));
            assertEquals(false, ReflectionTestUtils.invokeMethod(rules, "authorize",
                new MockHttpServletRequest("GET", "/api/account/password"), new MockHttpServletResponse()));
        } finally { SecurityContextHolder.clearContext(); }
    }
}
