package com.adplatform.service;

import static com.adplatform.service.BusinessRules.require;

import com.adplatform.dao.*;
import com.adplatform.dto.Requests.*;
import com.adplatform.dto.Responses;
import com.adplatform.model.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MemberService {

  private final MemberDao dao;
  private final AccountDao accounts;
  private final CredentialDao credentials;
  private final AccountService accountsService;
  private final OperationLogService audit;
  private final CredentialIssuer issuer;
  private final PublisherOwnershipService ownership;

  public MemberService(
    MemberDao dao,
    AccountDao accounts,
    CredentialDao credentials,
    AccountService accountsService,
    OperationLogService audit,
    CredentialIssuer issuer, PublisherOwnershipService ownership
  ) {
    this.dao = dao;
    this.accounts = accounts;
    this.credentials = credentials;
    this.accountsService = accountsService;
    this.audit = audit;
    this.issuer = issuer;
    this.ownership = ownership;
  }

  public Member own(String name) {
    var m = dao.own(accountsService.id(name));
    if (m == null) throw new ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "未找到会员信息"
    );
    return m;
  }

  public Member member(long id, boolean lock) {
    var m = dao.member(id, lock);
    if (m == null) throw new ResponseStatusException(
      HttpStatus.NOT_FOUND,
      "会员不存在"
    );
    return m;
  }

  public Map<String, Object> detail(long id) {
    var member = member(id, false);
    var m = Responses.member(member);
    m.put("credential", credentials.credential(id));
    m.put("connection_active", ownership.connected(id));
    m.put("reviews", dao.reviews(id));
    m.put("account", Responses.account(accounts.account(member.accountId())));
    return m;
  }

  public List<Map<String, Object>> list(
    String name,
    String type,
    String state
  ) {
    return dao
      .members(name, type, state)
      .stream()
      .map(Responses::member)
      .toList();
  }

  @Transactional
  public void resubmit(String name, Application a) {
    var own = own(name);
    long id = own.id();
    var m = member(id, true);
    require(
      "REJECTED".equals(m.reviewStatus()),
      "仅被驳回的申请可修改并重新提交"
    );
    dao.resubmit(id, a);
    audit.success("MEMBERS", "RESUBMIT", id);
  }

  @Transactional
  public void review(long id, String name, Review r) {
    var m = member(id, true);
    if ("APPROVED".equals(r.result())) ownership.requireOwner(m);
    require("PENDING".equals(m.reviewStatus()), "该申请已处理，请刷新");
    require(
      !"REJECTED".equals(r.result()) ||
        (r.reason() != null && !r.reason().isBlank()),
      "驳回原因必填"
    );
    dao.review(
      id,
      accountsService.id(name),
      r.result(),
      "REJECTED".equals(r.result()) ? r.reason() : null
    );
    if ("APPROVED".equals(r.result()) && "ACTIVE".equals(m.status())
        && "ACTIVE".equals(accounts.account(m.accountId()).status())) {
      issuer.issue(id);
      audit.success("CREDENTIALS", "ISSUE", id);
    }
    audit.success("MEMBERS", "REVIEW_" + r.result(), id);
  }

  @Transactional
  public void status(long id, String status) {
    member(id, true);
    dao.status(id, status);
    audit.success("MEMBERS", "MEMBER_" + status, id);
    if ("DISABLED".equals(status)) credentials.revoke(id);
  }

  @Transactional
  public void accountStatus(long id, String status) {
    var m = member(id, true);
    accounts.accountStatus(m.accountId(), status);
    audit.success("MEMBERS", "ACCOUNT_" + status, id);
    if ("DISABLED".equals(status)) credentials.revoke(id);
  }

  public boolean eligible(String name) {
    var m = dao.own(accountsService.id(name));
    return (
      m != null &&
      "APPROVED".equals(m.reviewStatus()) &&
      "ACTIVE".equals(m.status())
    );
  }
}
