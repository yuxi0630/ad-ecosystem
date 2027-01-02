package com.newsmedia.service;

import com.newsmedia.dao.ReaderDao;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReaderLoginTest {
    @Test void onlyAnActuallyDisabledAccountReturnsDisabled() {
        var dao = mock(ReaderDao.class);
        var encoder = mock(PasswordEncoder.class);
        var service = new ReaderService(dao, encoder, mock(AccountContactPublisher.class));
        when(dao.loginDisabled("disabled")).thenReturn(true);
        assertThrows(DisabledException.class, () -> service.authenticate("disabled", "password"));
        assertThrows(BadCredentialsException.class, () -> service.authenticate("missing", "password"));
    }
}
