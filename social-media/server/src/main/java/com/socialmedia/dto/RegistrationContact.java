package com.socialmedia.dto;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record RegistrationContact(@NotBlank @Pattern(regexp = "email|phone") String channel,
                                  @NotBlank @Size(max = 254) String recipient) {
    @AssertTrue(message = "请输入有效邮箱或带国家区号的手机号")
    public boolean isRecipientValid() {
        if (recipient == null) return false;
        String value = recipient.strip();
        return "email".equals(channel)
            ? value.matches("[A-Za-z0-9_%+.-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+")
            : "phone".equals(channel) && value.matches("1[0-9]{10}|\\+[1-9][0-9]{7,14}");
    }

    public String normalizedRecipient() {
        String value = recipient.strip();
        if ("email".equals(channel)) return value.toLowerCase(Locale.ROOT);
        return value.startsWith("+") ? value : "+86" + value;
    }

    public String duplicateMessage() {
        return "email".equals(channel) ? "该邮箱已被注册" : "该手机号已被注册";
    }
}
