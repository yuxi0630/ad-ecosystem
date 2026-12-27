package com.newsmedia.controller;

import com.newsmedia.dao.*;
import com.newsmedia.model.Reader;
import com.newsmedia.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommentDeletionTest {
    @Test void deletionRequiresTheAuthenticatedOwner() {
        var dao = mock(ReaderDao.class);
        var accounts = mock(ReaderService.class);
        var service = new NewsService(mock(NewsDao.class), dao, accounts);
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.deleteComment(9, null)).getStatusCode().value());
        verifyNoInteractions(dao);
        when(accounts.find("reader")).thenReturn(new Reader(7, "reader"));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.deleteComment(9, "reader")).getStatusCode().value());
        when(dao.deleteComment(9, 7)).thenReturn(true);
        assertDoesNotThrow(() -> service.deleteComment(9, "reader"));
        verify(dao, times(2)).deleteComment(9, 7);
    }
}
