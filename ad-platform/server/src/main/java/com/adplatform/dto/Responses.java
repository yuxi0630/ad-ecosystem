package com.adplatform.dto;

import com.adplatform.model.*;
import java.util.*;

public final class Responses {

  private Responses() {}

  public static Map<String, Object> account(Account value) {
    var result = new LinkedHashMap<String, Object>();
    result.put("id", value.id());
    result.put("username", value.username());
    result.put("role", value.role());
    result.put("status", value.status());
    result.put("created_at", value.createdAt());
    return result;
  }

  public static Map<String, Object> member(Member value) {
    var result = new LinkedHashMap<String, Object>();
    result.put("id", value.id());
    result.put("account_id", value.accountId());
    result.put("member_name", value.memberName());
    result.put("member_type", value.memberType());
    result.put("website_name", value.websiteName());
    result.put("website_url", value.websiteUrl());
    result.put("contact_name", value.contactName());
    result.put("contact_info", value.contactInfo());
    result.put("review_status", value.reviewStatus());
    result.put("status", value.status());
    result.put("rejection_reason", value.rejectionReason());
    result.put("reviewed_by", value.reviewedBy());
    result.put("reviewed_at", value.reviewedAt());
    result.put("created_at", value.createdAt());
    result.put("updated_at", value.updatedAt());
    return result;
  }
}
