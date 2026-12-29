package com.newsmedia.service;

import com.newsmedia.dao.NewsDao;
import com.newsmedia.dao.ReaderDao;
import com.newsmedia.dao.ReaderDao.Comment;
import com.newsmedia.model.Article;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NewsService {
    private final NewsDao dao;
    private final ReaderDao readers;
    private final ReaderService accounts;

    public NewsService(NewsDao dao, ReaderDao readers, ReaderService accounts) {
        this.dao = dao;
        this.readers = readers;
        this.accounts = accounts;
    }
    public List<String> categories() { return dao.categories(); }
    public List<Article> articles() { return dao.articles(); }
    @Transactional
    public Article article(long id) {
        dao.recordView(id);
        var article = dao.article(id);
        if (article == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "新闻不存在");
        return article;
    }

    public List<Comment> commentsForViewer(long articleId, String username) {
        var reader = username == null ? null : accounts.find(username);
        return readers.commentsForViewer(articleId, reader == null ? 0 : reader.id());
    }

    public void deleteComment(long id, String username) {
        var reader = username == null ? null : accounts.find(username);
        if (reader == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        if (!readers.deleteComment(id, reader.id()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "评论不存在或无权删除");
    }

    public List<Comment> comment(long articleId, String username, String body) {
        var reader = username == null ? null : accounts.find(username);
        if (reader == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录后可以发表评论");
        if (!readers.addComment(articleId, reader.id(), body.strip())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "新闻不存在");
        }
        return commentsForViewer(articleId, username);
    }
}

