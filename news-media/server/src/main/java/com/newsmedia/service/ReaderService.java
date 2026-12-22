package com.newsmedia.service;

import com.newsmedia.dao.ReaderDao;
import com.newsmedia.dto.RegistrationContact;
import com.newsmedia.model.Reader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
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

    public Reader register(String username, String password, RegistrationContact contact) {
        checkLength(password);
        if (!readers.register(username, passwords.encode(password), contact)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, contact.duplicateMessage());
        }
        contacts.publishFor(username);
        return readers.account(username).reader();
    }

    public Reader authenticate(String username, String password) {
        checkLength(password);
        var account = readers.account(username);
        if (!passwords.matches(password, account == null ? unknownUserHash : account.passwordHash()) || account == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        return account.reader();
    }

    private static void checkLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码最多 72 字节");
        }
    }
}
