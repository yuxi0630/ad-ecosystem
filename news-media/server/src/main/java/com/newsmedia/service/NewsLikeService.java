package com.newsmedia.service;

import com.newsmedia.dao.*;
import com.newsmedia.model.Reader;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NewsLikeService {
    private final NewsLikeDao likes;
    private final NewsDao news;
    private final ReaderService readers;
    public NewsLikeService(NewsLikeDao likes, NewsDao news, ReaderService readers) {
        this.likes = likes; this.news = news; this.readers = readers;
    }
    private Reader account(String username) {
        var reader = username == null ? null : readers.find(username);
        if (reader == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录后可以点赞");
        return reader;
    }
    private void article(long id) {
        if (news.article(id) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "新闻不存在");
    }
    public NewsLikeDao.State state(long id, String username) {
        article(id);
        var reader = username == null ? null : readers.find(username);
        return likes.state(id, reader == null ? null : reader.id());
    }
    @Transactional
    public NewsLikeDao.State set(long id, String username, boolean liked) {
        var reader = account(username);
        article(id);
        likes.set(id, reader.id(), liked);
        return likes.state(id, reader.id());
    }
    public List<NewsLikeDao.LikedArticle> articles(String username) { return likes.articles(account(username).id()); }
}
