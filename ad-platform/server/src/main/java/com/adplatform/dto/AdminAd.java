package com.adplatform.dto;

import com.adplatform.model.Ad;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record AdminAd(@JsonUnwrapped Ad ad, String applicantWebsite, String applicantWebsiteUrl,
                      String advertiserUsername, boolean submittedFromWebsite) {}
