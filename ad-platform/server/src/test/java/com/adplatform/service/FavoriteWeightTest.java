package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.BrowseEvent;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class FavoriteWeightTest {
    @Test void favoriteHasThreeTimesTheWeightOfBrowsingAndUsesTheSameDecay() {
        var service=new InterestService(mock(InterestDao.class),mock(IdentityDao.class),mock(ProductCatalogDao.class),new ObjectMapper(),mock(OperationLogService.class),2,30);
        var now=OffsetDateTime.now();var site=UUID.randomUUID();
        for(int age:List.of(0,1,7)) {
            var browse=new BrowseEvent(site,1,"category",List.of("tag"),now.minusDays(age));
            var favorite=new BrowseEvent(site,1,"category",List.of("tag"),now.minusDays(age),"FAVORITE");
            assertEquals(service.browseWeight(browse,now)*3,service.browseWeight(favorite,now),1e-12);
        }
    }
}
