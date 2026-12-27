package com.socialmedia.service;

import com.socialmedia.dao.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MediaComponentWiringTest {
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @Import({VisitorService.class, AdEventService.class})
    static class Wiring {
        @Bean VisitorDao visitors() { return mock(VisitorDao.class); }
        @Bean AdEventDao events() { return mock(AdEventDao.class); }
        @Bean AdReceiptDao receipts() { return mock(AdReceiptDao.class); }
        @Bean PlatformClient platform() { return mock(PlatformClient.class); }
    }

    @Test void localAdaptersUseTheirOwnDatabaseAndRegisterInheritedJobs() {
        try (var context = new AnnotationConfigApplicationContext(Wiring.class)) {
            var visitor = UUID.randomUUID();
            var choice = new VisitorDao.Choice("denied", false, false, false, 1, 1, null);
            when(context.getBean(VisitorDao.class).get(visitor)).thenReturn(choice);
            assertEquals(choice, context.getBean(VisitorService.class).preference(visitor));
            assertEquals(1, context.getBeansOfType(com.adecosystem.media.service.VisitorService.class).size());
            assertEquals(3, context.getBean(ScheduledTaskHolder.class).getScheduledTasks().size());
        }
    }
}
