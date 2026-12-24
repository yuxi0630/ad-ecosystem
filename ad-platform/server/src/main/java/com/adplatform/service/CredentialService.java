package com.adplatform.service;

import static com.adplatform.service.BusinessRules.require;

import com.adplatform.dao.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CredentialService {
    private final CredentialDao credentials;
    private final AccountDao accounts;
    private final MemberService members;
    private final OperationLogService audit;
    private final CredentialIssuer issuer;
    private final PublisherOwnershipService ownership;

    public CredentialService(CredentialDao credentials, AccountDao accounts, MemberService members,
                             OperationLogService audit, CredentialIssuer issuer, PublisherOwnershipService ownership) {
        this.credentials = credentials;
        this.accounts = accounts;
        this.members = members;
        this.audit = audit;
        this.issuer = issuer;
        this.ownership = ownership;
    }

    @Transactional
    public void generate(long id) {
        var member = members.member(id, true);
        ownership.requireOwner(member);
        require("APPROVED".equals(member.reviewStatus()) && "ACTIVE".equals(member.status()), "会员必须审核通过且正常启用");
        require("ACTIVE".equals(accounts.account(member.accountId()).status()), "账号已停用");
        issuer.issue(id);
        audit.success("CREDENTIALS", "ROTATE", id);
    }

    @Transactional
    public void revoke(long id) {
        members.member(id, true);
        credentials.revoke(id);
        audit.success("CREDENTIALS", "REVOKE", id);
    }
}
