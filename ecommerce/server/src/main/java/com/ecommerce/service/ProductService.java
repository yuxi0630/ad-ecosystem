package com.ecommerce.service;

import com.ecommerce.dao.ProductDao;
import com.ecommerce.dto.ShopRequests.ProductInput;
import com.ecommerce.model.Product;
import com.ecommerce.model.ProductReview;
import java.net.URI;
import java.text.Normalizer;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {
    private static final Logger LOG = LoggerFactory.getLogger(ProductService.class);
    private final ProductDao dao;
    private final UserService users;

    public ProductService(ProductDao dao, UserService users) {
        this.dao = dao;
        this.users = users;
    }

    public List<Product> list() { return dao.list(null); }

    public List<ProductReview> reviews(long id) { return dao.reviews(id); }

    public List<Product> own(String username) { return dao.list(users.require(username).id()); }

    public Product visible(long id) {
        var item = dao.visible(id);
        if (item == null) throw missing();
        return item;
    }

    public List<String> categories() { return dao.categories(); }

    public List<String> tags() { return dao.tags(); }

    public void addCategory(String name) { dao.addCategory(taxonomyName(name)); }

    public void addTag(String name) { dao.addTag(taxonomyName(name)); }

    @Transactional
    public Product create(String username, ProductInput input) {
        long owner = users.require(username).id();
        long id = dao.insert(owner, validated(input));
        LOG.info("product operation=create id={} owner={}", id, owner);
        return dao.own(id, owner);
    }

    @Transactional
    public Product update(String username, long id, ProductInput input) {
        long owner = users.require(username).id();
        if (!dao.update(id, owner, validated(input))) throw missing();
        LOG.info("product operation=update id={} owner={}", id, owner);
        return dao.own(id, owner);
    }

    @Transactional
    public void status(String username, long id, String status) {
        long owner = users.require(username).id();
        if (!dao.status(id, owner, status)) throw missing();
        LOG.info("product operation=status id={} owner={} status={}", id, owner, status);
    }

    private ProductInput validated(ProductInput input) {
        String category = taxonomyName(input.category());
        var tags = input.tags().stream().map(ProductService::taxonomyName).distinct().toList();
        if (!dao.categories().contains(category) || !dao.tags().containsAll(tags)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择已存在的分类和标签");
        }
        var image = input.imageUrl().strip();
        URI uri;
        try {
            uri = URI.create(image);
        } catch (IllegalArgumentException e) {
            throw badImage();
        }
        boolean relative = image.startsWith("/") && !image.startsWith("//") && uri.getRawAuthority() == null;
        boolean web = ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
            && uri.getHost() != null && uri.getRawUserInfo() == null;
        if (!relative && !web) throw badImage();
        return new ProductInput(input.name().strip(), input.price(), category, tags, input.description().strip(),
                                image, input.status());
    }

    private static String taxonomyName(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFKC).strip()
            .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        if (normalized.isBlank() || normalized.length() > 60) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "分类或标签名称无效");
        }
        return normalized;
    }

    private static ResponseStatusException badImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "图片地址须使用本站路径或 HTTP(S) 链接");
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在或无权操作");
    }
}

