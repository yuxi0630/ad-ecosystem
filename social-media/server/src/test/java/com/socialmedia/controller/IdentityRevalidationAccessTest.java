package com.socialmedia.controller;
import com.socialmedia.interceptor.MvcInterceptors;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
class IdentityRevalidationAccessTest {
    @Test void anonymousVisitorsCanRevalidateWithoutLogin() {
        SecurityContextHolder.clearContext();
        assertEquals(true,ReflectionTestUtils.invokeMethod(new MvcInterceptors(),"authorize",
            new MockHttpServletRequest("POST","/api/identity/revalidate"),new MockHttpServletResponse()));
    }
}