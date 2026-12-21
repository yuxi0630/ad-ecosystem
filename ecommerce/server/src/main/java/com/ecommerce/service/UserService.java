package com.ecommerce.service;

import com.ecommerce.dao.UserDao;
import com.ecommerce.dto.ShopRequests.*;
import com.ecommerce.model.ShopUser;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final UserDao dao;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authentication;

    public UserService(UserDao dao, PasswordEncoder encoder, AuthenticationManager authentication) {
        this.dao = dao;
        this.encoder = encoder;
        this.authentication = authentication;
    }

    public ShopUser require(String username) {
        var account = dao.find(username);
        if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请重新登录");
        return account.user();
    }

    public Authentication login(Login input) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return authentication.authenticate(UsernamePasswordAuthenticationToken
                .unauthenticated(input.username(), input.password()));
    }

    @Transactional
    public void register(Registration input) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码最多 72 字节");
        }
        if (UserDao.OPERATOR_USERNAME.equalsIgnoreCase(input.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该用户名不可注册");
        }
        Long id = dao.insertConsumer(input.username(), encoder.encode(input.password()), input.contact());
        if (id == null) throw new ResponseStatusException(HttpStatus.CONFLICT, input.contact().duplicateMessage());
    }

    @Transactional
    public ShopUser profile(String username, Profile input) {
        var user = require(username);
        dao.updateNickname(user.id(), input.nickname().strip());
        return require(username);
    }
}

