package com.adecosystem.media.service;

import com.adecosystem.media.dao.AdEventDao;
import com.adecosystem.media.dao.AdReceiptDao;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.server.ResponseStatusException;

public class AdEventService {
    private static final Logger LOG = LoggerFactory.getLogger(AdEventService.class);
    private final AdEventDao events;
    private final AdReceiptDao receipts;
    private final PlatformClient platform;
    public AdEventService(AdEventDao events, AdReceiptDao receipts, PlatformClient platform) {
        this.events=events;
        this.receipts=receipts;
        this.platform=platform;
    }

    public Map<String,String> accept(UUID viewer, String kind, UUID event, UUID delivery, OffsetDateTime timestamp) {
        if (!Set.of("impression","click").contains(kind)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "事件类型无效");
        if (!receipts.owns(delivery, viewer)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "广告分发记录不存在");
        var now = OffsetDateTime.now();
        if (timestamp.isBefore(now.minusDays(1)) || timestamp.isAfter(now.plusMinutes(5)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "事件时间无效或已过期");
        if (!events.enqueue(viewer,kind,event,delivery,timestamp))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "事件标识已用于其他事件");
        return Map.of("result","ACCEPTED");
    }

    @Scheduled(fixedDelay = 1000)
    public void flush() {
        if (!platform.configured()) return;
        for (var id : events.pending()) {
            var event = events.claim(id);
            if (event == null) continue;
            MDC.put("traceId", UUID.randomUUID().toString());
            try {
                platform.call("POST", "/api/site/events/"+event.kind(), Map.of("eventId", event.eventId(),
                    "deliveryId",event.deliveryId(),"timestamp",event.timestamp()));
                events.complete(id,true);
                LOG.info("ad event report event={} result=accepted",id);
            } catch (ResponseStatusException exception) {
                int status = exception.getStatusCode().value();
                if (status == 400 || status == 404 || status == 409 || status == 410 || status == 422) {
                    events.complete(id,false);
                    LOG.warn("ad event report event={} result=rejected status={}",id,status);
                } else {
                    events.retry(id);
                    LOG.warn("ad event report event={} result=retry status={}",id,status);
                }
            } finally { MDC.remove("traceId"); }
        }
    }

    @Scheduled(fixedDelay = 60000)
    public void expire() { events.expire(); }
}
