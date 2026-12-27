package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.AccountContactService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/site/identity/account-contact")
public class AccountContactController {
    record Contact(@NotNull UUID accountSubject, @NotBlank @Pattern(regexp = "email|phone") String channel,
                   @NotBlank @Size(max = 254) String recipient, boolean authorized, @Positive long consentVersion) {}

    private final AccountContactService contacts;
    private final SiteRequest requests;

    public AccountContactController(AccountContactService contacts, SiteRequest requests) {
        this.contacts = contacts;
        this.requests = requests;
    }

    @PostMapping
    public ApiResult<?> register(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, Contact.class);
        var contact = verified.input();
        contacts.register(verified.site(), contact.accountSubject(), contact.channel(), contact.recipient(), contact.authorized(), contact.consentVersion());
        return ApiResult.success(null);
    }
}
