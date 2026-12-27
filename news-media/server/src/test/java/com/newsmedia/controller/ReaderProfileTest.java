package com.newsmedia.controller;

import com.newsmedia.dao.ReaderDao;
import com.newsmedia.service.ReaderService;
import com.newsmedia.service.AccountContactPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReaderProfileTest {
    @Test void anonymousRequestsCannotReadOrChangeProfilesOrReadComments() {
        var service = mock(ReaderService.class);
        var controller = new ReaderController(service);
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> controller.profile(null)).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> controller.profile(null, new ReaderController.ProfileInput("昵称")));
        assertThrows(ResponseStatusException.class, () -> controller.comments(null));
        verifyNoInteractions(service);
    }

    @Test void profileUsesTheAuthenticatedAccount() {
        var service = mock(ReaderService.class);
        var controller = new ReaderController(service);
        controller.profile(() -> "reader_one");
        controller.profile(() -> "reader_one", new ReaderController.ProfileInput("昵称"));
        controller.comments(() -> "reader_one");
        verify(service).profile("reader_one");
        verify(service).updateProfile("reader_one", "昵称");
        verify(service).ownComments("reader_one");
    }

    @Test void nicknameIsTrimmedAndBlankNamesDoNotWrite() {
        var dao = mock(ReaderDao.class);
        var service = new ReaderService(dao, mock(PasswordEncoder.class), mock(AccountContactPublisher.class));
        when(dao.profile("reader_one")).thenReturn(new ReaderDao.Profile(1, "reader_one", "旧昵称", "email", "member@example.test"));
        service.updateProfile("reader_one", " 新昵称 ");
        verify(dao).nickname("reader_one", "新昵称");
        assertThrows(ResponseStatusException.class, () -> service.updateProfile("reader_one", "   "));
        verify(dao, times(1)).nickname(anyString(), anyString());
    }
}
