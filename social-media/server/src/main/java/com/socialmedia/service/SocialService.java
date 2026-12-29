package com.socialmedia.service;

import com.socialmedia.dao.SocialDao;
import com.socialmedia.dto.SocialInput;
import com.socialmedia.model.SocialModels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SocialService {
    private final SocialDao dao;
    private final PasswordEncoder encoder;
    private final AuthenticationManager manager;
    @Transactional
    public void changePassword(String username, com.adecosystem.account.PasswordChange.Input input) {
        var account = dao.account(username);
        if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请重新登录");
        var hash = com.adecosystem.account.PasswordChange.encode(input, account.passwordHash(), encoder);
        if (!dao.changePassword(account.user().id(), account.passwordHash(), hash))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "账号信息已变化，请重试");
    }

    public SocialService(SocialDao dao, PasswordEncoder encoder, AuthenticationManager manager) {
        this.dao = dao;
        this.encoder = encoder;
        this.manager = manager;
    }

    public User require(String name) {
        var account = dao.account(name);
        if (account == null) throw error(HttpStatus.UNAUTHORIZED, "会话已失效");
        return account.user();
    }

    public Authentication login(String name, String password) {
        if (longPassword(password)) throw new BadCredentialsException("Invalid credentials");
        return manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(normalize(name),password));
    }

    public void register(SocialInput.Registration input) {
        if (longPassword(input.password())) throw error(HttpStatus.BAD_REQUEST, "密码最多 72 字节");
        if (!dao.register(normalize(input.username()), encoder.encode(input.password()), input.nickname().strip(), input.contact())) {
            throw error(HttpStatus.CONFLICT, input.contact().duplicateMessage());
        }
    }

    public User profile(String username, SocialInput.Profile profile) {
        dao.profile(require(username).id(),profile.name().strip(),profile.bio().strip());
        return require(username);
    }

    public List<String> categories() { return dao.categories(); }
    public List<Post> posts() { return dao.posts(); }
    public List<Comment> commentsForViewer(String username) { return dao.commentsForViewer(username == null ? 0 : require(username).id()); }
    public List<Post> ownPosts(String username) { return dao.ownPosts(require(username).id()); }

    public Post postForViewer(long id, String username) {
        var post = dao.postForViewer(id, username == null ? 0 : require(username).id());
        if (post == null) throw error(HttpStatus.NOT_FOUND, "动态不存在");
        return post;
    }

    public Image imageForViewer(long id, String username) {
        var image = dao.imageForViewer(id, username == null ? 0 : require(username).id());
        if (image == null) throw error(HttpStatus.NOT_FOUND, "图片不存在");
        return image;
    }

    public Post post(long id) {
        var post = dao.post(id);
        if (post == null) throw error(HttpStatus.NOT_FOUND, "动态不存在");
        return post;
    }

    @Transactional
    public Post publish(String username, SocialInput.Post input) {
        if (!dao.categories().contains(input.category())) throw error(HttpStatus.BAD_REQUEST, "频道无效");
        var body = input.body().strip();
        var first = body.lines().findFirst().orElse(body);
        return post(dao.addPost(require(username).id(),prefix(first,36),prefix(body,140),body,input.category(),decode(input.cover())));
    }

    public void comment(String username, SocialInput.Comment input) {
        post(input.postId());
        dao.addComment(require(username).id(),input.postId(),input.body().strip());
    }

    public void deleteComment(String username, long id) {
        if (!dao.deleteComment(require(username).id(),id)) throw error(HttpStatus.NOT_FOUND, "评论不存在或无权删除");
    }

    public void deletePost(String username, long id) {
        if (!dao.deletePost(require(username).id(), id)) throw error(HttpStatus.NOT_FOUND, "动态不存在或无权删除");
    }

    public Map<Long,Reaction> reactions(String username) { return dao.reactions(require(username).id()); }

    public void reaction(String username, long postId, SocialInput.Reaction input) {
        post(postId);
        dao.reaction(require(username).id(),postId,input.kind(),input.active());
    }

    private static Image decode(String data) {
        if (data == null || data.isBlank()) return null;
        int comma = data.indexOf(',');
        if (comma < 0) throw error(HttpStatus.BAD_REQUEST, "图片格式无效");
        byte[] contents;
        try { contents = Base64.getDecoder().decode(data.substring(comma + 1)); }
        catch (IllegalArgumentException e) { throw error(HttpStatus.BAD_REQUEST, "图片格式无效"); }
        if (contents.length < 12 || contents.length > 1_048_576) throw error(HttpStatus.BAD_REQUEST, "图片须小于 1 MB");
        var hex = HexFormat.of().formatHex(contents, 0, 12);
        String type = switch (data.substring(0,comma)) {
            case "data:image/jpeg;base64" -> hex.startsWith("ffd8ff") ? "image/jpeg" : null;
            case "data:image/png;base64" -> hex.startsWith("89504e470d0a1a0a") ? "image/png" : null;
            case "data:image/gif;base64" -> hex.startsWith("474946383761") || hex.startsWith("474946383961") ? "image/gif" : null;
            case "data:image/webp;base64" -> hex.startsWith("52494646") && hex.endsWith("57454250") ? "image/webp" : null;
            default -> null;
        };
        if (type == null) throw error(HttpStatus.BAD_REQUEST,"仅支持 JPG、PNG、GIF 和 WebP");
        return new Image(type,contents);
    }

    private static String prefix(String text,int limit) {
        int count = text.codePointCount(0,text.length());
        return count <= limit ? text : text.substring(0,text.offsetByCodePoints(0,limit)) + "…";
    }
    private static String normalize(String name) { return name.strip().toLowerCase(Locale.ROOT); }
    private static boolean longPassword(String password) { return password.getBytes(StandardCharsets.UTF_8).length > 72; }
    private static ResponseStatusException error(HttpStatus status,String message) { return new ResponseStatusException(status,message); }
}

