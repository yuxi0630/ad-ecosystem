package com.newsmedia.service;

import com.newsmedia.dao.ReaderDao;
import com.newsmedia.dto.RegistrationContact;
import com.newsmedia.model.Reader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReaderService {
    private final ReaderDao readers;
    private final PasswordEncoder passwords;
    private final AccountContactPublisher contacts;
    private final String unknownUserHash;

    @Transactional
    public void changePassword(String username, com.adecosystem.account.PasswordChange.Input input) {
        var account = readers.account(username);
        if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请重新登录");
        var hash = com.adecosystem.account.PasswordChange.encode(input, account.passwordHash(), passwords);
        if (!readers.changePassword(account.reader().id(), account.passwordHash(), hash))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "账号信息已变化，请重试");
    }

    public ReaderService(ReaderDao readers, PasswordEncoder passwords, AccountContactPublisher contacts) {
        this.readers = readers;
        this.passwords = passwords;
        this.contacts = contacts;
        this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
    }

    public Reader find(String username) {
        var account = readers.account(username);
        return account == null ? null : account.reader();
    }

    public ReaderDao.Profile profile(String username) {
        var profile = readers.profile(username);
        if (profile == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return profile;
    }

    @Transactional
    public ReaderDao.Profile updateProfile(String username, String nickname) {
        profile(username);
        if (nickname == null || nickname.isBlank() || nickname.strip().length() > 40)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "昵称须为 1 至 40 个字符");
        readers.nickname(username, nickname.strip());
        return profile(username);
    }

    public List<ReaderDao.OwnComment> ownComments(String username) {
        profile(username);
        return readers.ownComments(username);
    }

    public Reader register(String username, String password, RegistrationContact contact) {
        checkLength(password);
        if (!readers.register(username, passwords.encode(password), contact)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, contact.duplicateMessage());
        }
        contacts.publishFor(username);
        return readers.account(username).reader();
    }

    public Reader authenticate(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new org.springframework.security.authentication.BadCredentialsException("用户名或密码错误");
        var account = readers.account(username);
        if (account == null && readers.loginDisabled(username))
            throw new org.springframework.security.authentication.DisabledException("账号已停用");
        if (!passwords.matches(password, account == null ? unknownUserHash : account.passwordHash()) || account == null) {
            throw new org.springframework.security.authentication.BadCredentialsException("用户名或密码错误");
        }
        return account.reader();
    }

    private static void checkLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码最多 72 字节");
        }
    }
}
