package com.socialmedia.config;

import com.socialmedia.dao.SocialDao;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginStatusTest {
    @Test void onlyAnActuallyDisabledAccountReturnsDisabled() {
        var dao = mock(SocialDao.class);
        var encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn("dummy-password-hash");
        var manager = new MediaSecurity().manager(dao, encoder);
        when(dao.loginDisabled("disabled")).thenReturn(true);
        assertThrows(DisabledException.class, () -> manager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated("disabled", "password")));
        assertThrows(BadCredentialsException.class, () -> manager.authenticate(
            UsernamePasswordAuthenticationToken.unauthenticated("missing", "password")));
    }
}
