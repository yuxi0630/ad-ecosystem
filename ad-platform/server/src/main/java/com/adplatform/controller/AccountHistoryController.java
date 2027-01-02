package com.adplatform.controller;

import com.adplatform.dao.AccountContactDao;
import com.adplatform.dto.ApiResult;
import com.adplatform.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class AccountHistoryController {
    record Link(@NotNull UUID visitorId,@NotNull UUID accountSubject,@Positive long accountConsentVersion,@NotNull OffsetDateTime linkedAt) {}
    private final SiteRequest requests;
    private final AccountContactDao contacts;
    private final InterestService interests;
    public AccountHistoryController(SiteRequest requests,AccountContactDao contacts,InterestService interests) {
        this.requests=requests;this.contacts=contacts;this.interests=interests;
    }
    @PostMapping("/api/site/identity/account-history")
    public ApiResult<?> link(HttpServletRequest request,HttpServletResponse response) throws IOException {
        var verified=requests.read(request,response,Link.class);
        var input=verified.input();var site=verified.site();
        UUID profile="ADVERTISER".equals(site.memberType())
            ? AccountContactService.accountProfile(site,input.accountSubject()) : contacts.linkedProfile(site.siteId(),input.accountSubject());
        interests.associate(site,input.visitorId(),input.accountSubject(),input.accountConsentVersion(),input.linkedAt(),profile);
        return ApiResult.success(null);
    }
}
