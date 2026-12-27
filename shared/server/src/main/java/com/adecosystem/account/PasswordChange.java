package com.adecosystem.account;

import java.nio.charset.StandardCharsets;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

public final class PasswordChange {
    private PasswordChange() {}
    public record Input(@NotBlank @Size(max=72) String currentPassword,
                        @NotBlank @Size(min=6,max=72) String newPassword,
                        @NotBlank @Size(max=72) String confirmPassword) {}

    public static String encode(Input input, String hash, PasswordEncoder encoder) {
        if (input.currentPassword() == null || input.newPassword() == null || input.confirmPassword() == null
                || input.newPassword().length() < 6 || input.newPassword().isBlank()
                || input.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || input.newPassword().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "新密码至少 6 位，密码最多 72 字节");
        if (!input.newPassword().equals(input.confirmPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "两次输入的新密码不一致");
        if (!encoder.matches(input.currentPassword(), hash))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前密码不正确");
        return encoder.encode(input.newPassword());
    }
}
