package com.adplatform.service;

import com.adplatform.dao.BillingDao;
import com.adplatform.model.SignedSite;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BillingService {
    public record Outcome(String result, Long billingId) {}
    private static final Logger LOG = LoggerFactory.getLogger(BillingService.class);
    private final BillingDao dao;
    public BillingService(BillingDao dao) { this.dao = dao; }

    @Transactional
    public Outcome event(SignedSite site, boolean impression, UUID deliveryId, UUID eventId, OffsetDateTime timestamp) {
        if (!"PUBLISHER".equals(site.memberType())) throw reject(HttpStatus.FORBIDDEN, "仅媒体可上报广告事件");
        var delivery = dao.lock(deliveryId,site.siteId());
        if (delivery == null) throw reject(HttpStatus.NOT_FOUND, "广告分发记录不存在");
        var now = OffsetDateTime.now();
        var earliest = impression ? delivery.deliveredAt().plusSeconds(1) : delivery.deliveredAt();
        if (now.isAfter(delivery.deliveredAt().plusDays(1)) || now.isBefore(earliest)
                || timestamp.isBefore(earliest.minusSeconds(5)) || timestamp.isAfter(now.plusMinutes(5))) {
            throw reject(HttpStatus.BAD_REQUEST, "事件已过期或时间无效");
        }
        if (!dao.record(impression,deliveryId,eventId,timestamp)) {
            LOG.info("ad event delivery={} event={} result=duplicate", deliveryId,eventId);
            return new Outcome("DUPLICATE",null);
        }
        boolean billable = impression == "CPM".equals(delivery.billingType());
        if (!billable) {
            LOG.info("ad event delivery={} event={} result=recorded", deliveryId,eventId);
            return new Outcome("RECORDED",null);
        }
        BigDecimal fee = impression ? delivery.unitPrice().movePointLeft(3) : delivery.unitPrice();
        boolean charged = dao.debit(delivery.adId(),fee);
        BigDecimal amount = charged ? fee : BigDecimal.ZERO;
        String result = charged ? "CHARGED" : "SKIPPED_BUDGET";
        long ledger = dao.ledger(delivery,eventId,fee,amount,amount.multiply(delivery.mediaShare()),result);
        LOG.atLevel(charged ? org.slf4j.event.Level.INFO : org.slf4j.event.Level.WARN)
            .log("billing delivery={} event={} ledger={} result={}", deliveryId,eventId,ledger,result);
        return new Outcome(result,ledger);
    }

    private static ResponseStatusException reject(HttpStatus status,String message) {
        return new ResponseStatusException(status,message);
    }
}

