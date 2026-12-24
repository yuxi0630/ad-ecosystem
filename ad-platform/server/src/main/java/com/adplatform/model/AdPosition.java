package com.adplatform.model;

import java.util.List;

/** Positions reserved by the media templates, independent of managed ad slots. */
public record AdPosition(String positionCode, String name, String format, String size) {
    public static final List<AdPosition> PRESETS = List.of(
        new AdPosition("banner", "顶部横幅", "横幅", "1200×240"),
        new AdPosition("sidebar", "侧栏广告", "侧边栏", "300×250"),
        new AdPosition("feed", "信息流广告", "信息流", "600×300"),
        new AdPosition("article-comments", "评论区前（新闻详情）", "信息流", "600×300")
    );

    public static AdPosition find(String code) {
        return PRESETS.stream().filter(position -> position.positionCode().equals(code)).findFirst().orElse(null);
    }

    public String creativeFormat() { return "article-comments".equals(positionCode) ? "feed" : positionCode; }
}
