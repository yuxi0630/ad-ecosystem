package com.newsmedia.service;

import com.newsmedia.dao.NewsDao;
import com.newsmedia.model.Article;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NewsService {
    private final NewsDao dao;
    public NewsService(NewsDao dao) { this.dao = dao; }
    public List<String> categories() { return dao.categories(); }
    public List<Article> articles() { return dao.articles(); }
    @Transactional
    public Article article(long id) {
        dao.recordView(id);
        var article = dao.article(id);
        if (article == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "新闻不存在");
        return article;
    }
}

