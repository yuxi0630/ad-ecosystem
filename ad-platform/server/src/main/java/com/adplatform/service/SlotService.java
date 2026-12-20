package com.adplatform.service;

import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SlotService {
    public record Input(UUID siteId, String title, String format, String size, String status) {}
    private final DeliveryDao dao;
    private final MemberService members;
    private final OperationLogService audit;
    public SlotService(DeliveryDao dao, MemberService members, OperationLogService audit) {
        this.dao = dao;
        this.members = members;
        this.audit = audit;
    }

    public List<AdSlot> list(String user, boolean admin) {
        return dao.slots(admin ? null : own(user));
    }

    @Transactional
    public AdSlot save(String user, boolean admin, Long id, Input input) {
        UUID site = admin ? input.siteId() : own(user);
        if (site == null || !dao.publisherSite(site)) throw error(HttpStatus.CONFLICT, "媒体站点凭证未启用");
        String code = switch (Objects.toString(input.format(), "")) {
            case "横幅" -> "banner";
            case "侧边栏" -> "sidebar";
            case "信息流" -> "feed";
            default -> throw error(HttpStatus.BAD_REQUEST, "广告位形式无效");
        };
        if (input.title() == null || input.title().isBlank() || input.title().length() > 100
                || input.size() == null || !input.size().matches("[1-9][0-9]{0,3}[×x][1-9][0-9]{0,3}")
                || input.status() == null || !Set.of("ACTIVE", "DISABLED").contains(input.status())) {
            throw error(HttpStatus.BAD_REQUEST, "请填写广告位名称、尺寸及状态");
        }
        long saved = id == null ? dao.insertSlot(site, code, input.title(), input.format(), input.size(), input.status()) : id;
        if (id != null && !dao.updateSlot(id, site, code, input.title(), input.format(), input.size(), input.status())) {
            throw error(HttpStatus.NOT_FOUND, "广告位不存在或无权操作");
        }
        audit.success("SLOTS", id == null ? "CREATE" : "UPDATE_" + input.status(), saved);
        return dao.slot(saved);
    }

    private UUID own(String user) {
        var m = members.own(user);
        UUID site = dao.publisherSite(m.id());
        if (site == null) throw error(HttpStatus.FORBIDDEN, "媒体站点须审核通过并启用凭证");
        return site;
    }

    private static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}

