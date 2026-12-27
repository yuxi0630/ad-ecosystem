package com.adplatform.service;

import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import com.adplatform.model.AdPosition;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SlotService {
    @org.springframework.beans.factory.annotation.Value("${NEWS_MEDIA_PUBLIC_URL:http://localhost:3003}")
    private String newsUrl = "http://localhost:3003";
    public record Input(UUID siteId, String title, String positionCode, String status) {}
    private final DeliveryDao dao;
    private final MemberService members;
    private final OperationLogService audit;
    private final PublisherOwnershipService ownership;
    public SlotService(DeliveryDao dao, MemberService members, OperationLogService audit, PublisherOwnershipService ownership) {
        this.dao = dao;
        this.members = members;
        this.audit = audit;
        this.ownership = ownership;
    }

    public List<AdSlot> list(String user, boolean admin) {
        return dao.slots(admin ? null : own(user));
    }

    public List<AdPosition> positions(String user, boolean admin, UUID site) {
        if (!admin) site = own(user);
        return site == null ? AdPosition.PRESETS : positionsForWebsite(dao.publisherWebsite(site));
    }

    public List<AdPosition> positionsForWebsite(String website) {
        boolean news = website != null && PublisherOwnershipService.origin(website).equals(PublisherOwnershipService.origin(newsUrl));
        return AdPosition.PRESETS.stream().filter(position -> news || !position.positionCode().equals("article-comments")).toList();
    }

    @Transactional
    public AdSlot save(String user, boolean admin, Long id, Input input) {
        if (admin) throw error(HttpStatus.FORBIDDEN, "管理员仅可查看广告位，请由所属媒体操作");
        UUID site = own(user);
        if (site == null || !dao.publisherSite(site)) throw error(HttpStatus.CONFLICT, "媒体站点凭证未启用");
        var position = AdPosition.find(input.positionCode());
        if (position == null) throw error(HttpStatus.BAD_REQUEST, "请选择媒体预设展示位置");
        String code = position.positionCode();
        if (code.equals("article-comments") && !positionsForWebsite(dao.publisherWebsite(site)).contains(position)) {
            throw error(HttpStatus.BAD_REQUEST, "该媒体没有预设此展示位置");
        }
        if (input.title() == null || input.title().isBlank() || input.title().length() > 100
                || input.status() == null || !Set.of("ACTIVE", "DISABLED").contains(input.status())) {
            throw error(HttpStatus.BAD_REQUEST, "请填写广告位名称及状态");
        }
        var existing = id == null ? null : dao.slot(id);
        if (id != null && (existing == null || !existing.siteId().equals(site))) throw error(HttpStatus.NOT_FOUND, "广告位不存在或无权操作");
        if (existing != null && !existing.code().equals(code)) throw error(HttpStatus.BAD_REQUEST, "展示位置不可修改，请编辑对应位置的广告位");
        String size = position.size();
        long saved;
        try {
            saved = id == null ? dao.insertSlot(site, code, input.title().trim(), position.format(), size, input.status()) : id;
            if (id != null && !dao.updateSlot(id, site, code, input.title().trim(), position.format(), size, input.status())) {
                throw error(HttpStatus.NOT_FOUND, "广告位不存在或无权操作");
            }
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            throw error(HttpStatus.CONFLICT, "该展示位置已有广告位，请编辑或启用现有广告位");
        }
        audit.success("SLOTS", id == null ? "CREATE" : "UPDATE_" + input.status(), saved);
        return dao.slot(saved);
    }

    @Transactional
    public void delete(String user, boolean admin, long id) {
        if (admin) throw error(HttpStatus.FORBIDDEN, "管理员仅可查看广告位，请由所属媒体操作");
        UUID site = own(user);
        var existing = dao.slot(id);
        if (existing == null || (site != null && !existing.siteId().equals(site))
                || !dao.deleteSlot(id, existing.siteId())) {
            throw error(HttpStatus.NOT_FOUND, "广告位不存在或无权操作");
        }
        audit.success("SLOTS", "DELETE", id);
    }

    private UUID own(String user) {
        var m = members.own(user);
        UUID site = dao.publisherSite(m.id());
        if (site == null) throw error(HttpStatus.FORBIDDEN, "媒体站点须审核通过并启用凭证");
        ownership.requireOwner(m);
        ownership.requireConnected(site);
        return site;
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}

