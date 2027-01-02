package com.adecosystem.security;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Locale;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.ObjectMapper;

public final class AccountSecurityFilter extends OncePerRequestFilter {
    public static final String ACCOUNT_ID=AccountSecurityFilter.class.getName()+".id";
    public static final String VERSION=AccountSecurityFilter.class.getName()+".version";
    private final AccountSecurity security;
    private final ObjectMapper mapper;
    private final String application;
    private final String loginPath;
    private final String passwordPath;
    private VisitorIdentityLifecycle identityLifecycle;
    public void setIdentityLifecycle(VisitorIdentityLifecycle lifecycle) {this.identityLifecycle=lifecycle;}
    public AccountSecurityFilter(AccountSecurity security,ObjectMapper mapper,String application) {
        this.security=security;this.mapper=mapper;this.application=application;
        this.loginPath=application.equals("ecommerce")?"/api/login":"/api/auth/login";
        this.passwordPath=application.equals("ad-platform")?"/api/auth/password":"/api/account/password";
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        try {
            String path=request.getServletPath().isEmpty()?request.getRequestURI():request.getServletPath();
            if("POST".equals(request.getMethod()) && path.equals(loginPath)) { login(request,response,chain);return; }
            var authentication=authenticated();
            var sessionStamp=authentication==null?null:readStamp(request);
            if(authentication!=null && (sessionStamp==null || !Objects.equals(sessionStamp,security.stamp(authentication.getName())))) {
                expire(request);error(response,401,"UNAUTHORIZED","会话已失效，请重新登录");return;
            }
            if(authentication!=null && "PUT".equals(request.getMethod()) && path.equals(passwordPath)) {
                var buffered=new ContentCachingResponseWrapper(response);
                boolean changed=security.changePassword(authentication.getName(),sessionStamp,() -> run(chain,request,buffered));
                if(changed) expire(request);
                buffered.copyBodyToResponse();return;
            }
            chain.doFilter(request,response);
            // Registration may also sign a new account in.
            if(authentication==null && response.getStatus()>=200 && response.getStatus()<300) remember(request);
        } catch(AccountSecurity.ExpiredSession error) {
            expire(request);error(response,401,"UNAUTHORIZED","会话已失效，请重新登录");
        } catch(DataAccessException error) {
            logger.error("Account security database unavailable: "+error.getClass().getSimpleName());
            error(response,503,"SERVICE_UNAVAILABLE","账号安全校验暂不可用，请稍后重试");
        } catch(FlowFailure error) {
            if(error.getCause() instanceof IOException cause) throw cause;
            throw (ServletException)error.getCause();
        }
    }
    private void login(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws IOException,ServletException {
        byte[] body=request.getInputStream().readNBytes(8193);
        if(body.length>8192) {error(response,413,"PAYLOAD_TOO_LARGE","登录请求过大");return;}
        var cached=new BodyRequest(request,body);
        String username;
        try { var json=mapper.readTree(body);username=json==null?"":json.path("username").asText(""); }
        catch(tools.jackson.core.JacksonException error) {chain.doFilter(cached,response);return;}
        if(application.equals("social-media")) username=username.strip().toLowerCase(Locale.ROOT);
        if(username.isBlank()) {chain.doFilter(cached,response);return;}
        // Invalid long usernames still share a persistent failure counter that fits the database key.
        if(username.length()>64) username=longUsernameKey(username);
        var buffered=new ContentCachingResponseWrapper(response);
        var attempt=security.login(username,() -> {
            int result=run(chain,cached,buffered);
            if(result>=200 && result<300) {
                remember(cached);
                var auth=authenticated();
                if(identityLifecycle!=null && auth!=null) identityLifecycle.login(cached,buffered,auth.getName());
            }
            return result;
        });
        if(attempt.locked()) {
            buffered.resetBuffer();buffered.setHeader("Retry-After",Long.toString(attempt.retryAfterSeconds()));
            error(buffered,429,"TOO_MANY_REQUESTS","用户名或密码连续错误5次，请在"+attempt.retryAfterSeconds()+"秒后重试");
        } else if(attempt.failures()>0) {
            buffered.resetBuffer();
            error(buffered,401,"UNAUTHORIZED","用户名或密码错误，已输错"+attempt.failures()+"次，还剩"+(5-attempt.failures())+"次机会");
        }
        buffered.copyBodyToResponse();
    }
    private void remember(HttpServletRequest request) {
        var authentication=authenticated();
        if(authentication==null) return;
        var stamp=security.stamp(authentication.getName());
        if(stamp==null) throw new AccountSecurity.ExpiredSession();
        var session=request.getSession();
        session.setAttribute(ACCOUNT_ID,stamp.accountId());session.setAttribute(VERSION,stamp.version());
    }
    private static String longUsernameKey(String username) {
        try {
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(username.getBytes(StandardCharsets.UTF_8));
            return "~"+java.util.HexFormat.of().formatHex(digest).substring(0,63);
        } catch(java.security.NoSuchAlgorithmException error) {throw new IllegalStateException(error);}
    }
    private static AccountSecurity.Stamp readStamp(HttpServletRequest request) {
        var session=request.getSession(false);
        if(session==null || !(session.getAttribute(ACCOUNT_ID) instanceof Long id) || !(session.getAttribute(VERSION) instanceof Long version)) return null;
        return new AccountSecurity.Stamp(id,version);
    }
    private static Authentication authenticated() {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        return auth!=null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)?auth:null;
    }
    private static void expire(HttpServletRequest request) {
        var session=request.getSession(false);if(session!=null) session.invalidate();SecurityContextHolder.clearContext();
    }
    private static void error(HttpServletResponse response,int status,String code,String message) throws IOException {
        response.setStatus(status);response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(("{\"code\":\""+code+"\",\"message\":\""+message+"\",\"data\":null}").getBytes(StandardCharsets.UTF_8));
    }
    private static int run(FilterChain chain,HttpServletRequest request,HttpServletResponse response) {
        try {chain.doFilter(request,response);return response.getStatus();}
        catch(IOException|ServletException error) {throw new FlowFailure(error);}
    }
    private static final class FlowFailure extends RuntimeException { FlowFailure(Exception error) {super(error);} }
    private static final class BodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;
        BodyRequest(HttpServletRequest request,byte[] body) {super(request);this.body=body;}
        @Override public ServletInputStream getInputStream() {
            var input=new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override public int read() {return input.read();}
                @Override public boolean isFinished() {return input.available()==0;}
                @Override public boolean isReady() {return true;}
                @Override public void setReadListener(ReadListener listener) {throw new UnsupportedOperationException("Synchronous login request");}
            };
        }
        @Override public BufferedReader getReader() {return new BufferedReader(new InputStreamReader(getInputStream(),StandardCharsets.UTF_8));}
    }
}
