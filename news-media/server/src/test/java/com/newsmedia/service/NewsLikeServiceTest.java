package com.newsmedia.service;

import com.newsmedia.dao.*;
import com.newsmedia.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewsLikeServiceTest {
    final NewsLikeDao likes = mock(NewsLikeDao.class);
    final NewsDao news = mock(NewsDao.class);
    final ReaderService readers = mock(ReaderService.class);
    final NewsLikeService service = new NewsLikeService(likes, news, readers);

    @Test void anonymousVisitorsCannotWriteLikesOrReadPrivateHistory() {
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> service.set(3, null, true)).getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> service.articles(null));
        verifyNoInteractions(likes);
    }

    @Test void likesAndCancellationUseTheSignedInAccount() {
        when(readers.find("reader")).thenReturn(new Reader(7, "reader"));
        when(news.article(3)).thenReturn(mock(Article.class));
        when(likes.state(3, 7L)).thenReturn(new NewsLikeDao.State(1, true));
        assertTrue(service.set(3, "reader", true).liked());
        verify(likes).set(3, 7, true);
        when(likes.state(3, 7L)).thenReturn(new NewsLikeDao.State(0, false));
        assertFalse(service.set(3, "reader", false).liked());
        verify(likes).set(3, 7, false);
        service.articles("reader");
        verify(likes).articles(7);
    }

    @Test void unavailableArticlesCannotBeLiked() {
        when(readers.find("reader")).thenReturn(new Reader(7, "reader"));
        assertEquals(404, assertThrows(ResponseStatusException.class, () -> service.set(3, "reader", true)).getStatusCode().value());
        verifyNoInteractions(likes);
    }
}
