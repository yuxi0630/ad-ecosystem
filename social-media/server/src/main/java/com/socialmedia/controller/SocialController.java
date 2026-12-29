package com.socialmedia.controller;

import com.socialmedia.dto.*;
import com.socialmedia.model.SocialModels.User;
import com.socialmedia.service.AccountContactPublisher;
import com.socialmedia.service.SocialService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.security.Principal;
import org.slf4j.*;
import org.springframework.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SocialController {
    public record Session(User user) {}
    private static final Logger LOG = LoggerFactory.getLogger(SocialController.class);
    private final SocialService service;
    private final AccountContactPublisher contacts;
    public SocialController(SocialService service, AccountContactPublisher contacts) {
        this.service = service;
        this.contacts = contacts;
    }

    @GetMapping("/auth/session")
    public ApiResult<Session> session(Principal user) {
        return ApiResult.success(new Session(user == null ? null : service.require(user.getName())));
    }

    @PostMapping("/auth/login")
    public ApiResult<Session> login(@Valid @RequestBody SocialInput.Login input,
                                    HttpServletRequest request,HttpServletResponse response) {
        return authenticate(input.username(),input.password(),request,response);
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Session> register(@Valid @RequestBody SocialInput.Registration input,
                                      HttpServletRequest request,HttpServletResponse response) {
        service.register(input);
        var session = authenticate(input.username(),input.password(),request,response);
        contacts.publishFor(session.data().user().username());
        return session;
    }

    @PostMapping("/profile")
    public ApiResult<?> profile(Principal user,@Valid @RequestBody SocialInput.Profile input) {
        return ApiResult.success(service.profile(user.getName(),input));
    }

    @GetMapping("/content-categories")
    public ApiResult<?> categories() { return ApiResult.success(service.categories()); }

    @GetMapping("/articles")
    public ApiResult<?> articles() { return ApiResult.success(service.posts()); }

    @GetMapping("/reader/posts")
    public ApiResult<?> ownPosts(Principal user) { return ApiResult.success(service.ownPosts(user.getName())); }

    @GetMapping("/articles/{id}")
    public ApiResult<?> article(@PathVariable long id, Principal user) { return ApiResult.success(service.postForViewer(id,user == null ? null : user.getName())); }

    @GetMapping("/articles/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id, Principal user) {
        var image = service.imageForViewer(id,user == null ? null : user.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType(image.contentType())).body(image.bytes());
    }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> publish(Principal user,@Valid @RequestBody SocialInput.Post input) {
        return ApiResult.success(service.publish(user.getName(),input));
    }

    @GetMapping("/comments")
    public ApiResult<?> comments(Principal user) { return ApiResult.success(service.commentsForViewer(user == null ? null : user.getName())); }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(Principal user, @PathVariable long id) { service.deletePost(user.getName(), id); }

    @PostMapping("/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> comment(Principal user,@Valid @RequestBody SocialInput.Comment input) {
        service.comment(user.getName(),input);
        return ApiResult.success(null);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(Principal user,@PathVariable long id) { service.deleteComment(user.getName(),id); }

    @GetMapping("/reactions")
    public ApiResult<?> reactions(Principal user) { return ApiResult.success(service.reactions(user.getName())); }

    @PutMapping("/reactions/{postId}")
    public ApiResult<?> reaction(Principal user,@PathVariable long postId,@Valid @RequestBody SocialInput.Reaction input) {
        service.reaction(user.getName(),postId,input);
        return ApiResult.success(service.reactions(user.getName()));
    }

    private ApiResult<Session> authenticate(String username,String password,HttpServletRequest request,HttpServletResponse response) {
        var authentication = service.login(username,password);
        if (request.getSession(false) != null) request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context,request,response);
        new HttpSessionCsrfTokenRepository().saveToken(null,request,response);
        LOG.info("authentication result=success");
        return ApiResult.success(new Session(service.require(authentication.getName())));
    }
}
