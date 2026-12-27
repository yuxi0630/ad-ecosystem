package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dao.ReportingDao.Scope;
import com.adplatform.model.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportingAccessTest {
    final ReportingDao dao = mock(ReportingDao.class);
    final FinanceDao finance = mock(FinanceDao.class);
    final MemberService members = mock(MemberService.class);
    final CredentialDao credentials = mock(CredentialDao.class);
    final ReportingService service = new ReportingService(dao,credentials,members,finance);
    final UUID media = UUID.randomUUID();
    final LocalDate day = LocalDate.of(2026,12,1);
    final ReportingFilter filter = new ReportingFilter(day,day,null,null,null,999L);

    UsernamePasswordAuthenticationToken user(String role) {
        var user = new UsernamePasswordAuthenticationToken(role,"",List.of(new SimpleGrantedAuthority("ROLE_"+role)));
        var now = OffsetDateTime.now();
        when(members.own(role)).thenReturn(new Member(7,9,"会员",role,"网站","https://example.test","APPROVED","ACTIVE",null,null,null,now,now));
        if (role.equals("PUBLISHER")) when(credentials.credential(7)).thenReturn(new SiteCredential(media,"key","ACTIVE",now,now));
        return user;
    }
    @Test void everyFinanceRequestUsesTheAuthenticatedOwnerRegardlessOfFilters() {
        var advertiser = user("ADVERTISER");
        service.records(advertiser,filter,null,1,10);
        verify(finance).records(new Scope(7L,null,false,false),filter,null,1,10);
        service.statements(advertiser,filter,"PUBLISHER",999L,1,10);
        verify(finance).statements(new Scope(7L,null,false,false),filter,"PUBLISHER",999L,1,10);
        var publisher = user("PUBLISHER");
        service.records(publisher,filter,null,1,10);
        verify(finance).records(new Scope(null,media,true,false),filter,null,1,10);
    }
    @Test void foreignStatementCannotBeUsedToReadAnotherAccountsRecords() {
        var advertiser = user("ADVERTISER");
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.statementRecords(advertiser,99,1,10)).getStatusCode().value());
        verify(finance).statement(new Scope(7L,null,false,false),99);
        verify(finance,never()).records(any(),any(),any(),anyInt(),anyInt());
    }
    @Test void administratorCanReadAMediaStatementButAmountsRemainStatementSpecific() {
        var admin = user("ADMIN");
        when(finance.statement(new Scope(null,null,false,true),10)).thenReturn(Map.of("kind","PUBLISHER","memberId",7L,"siteId",media,"period",day));
        service.statementRecords(admin,10,2,10);
        verify(finance).records(new Scope(null,media,true,false),new ReportingFilter(day,day,null,null,null),"CHARGED",2,10);
    }
    @Test void invalidPagingAndStatusAreRejectedBeforeAnyQuery() {
        var admin = user("ADMIN");
        assertThrows(ResponseStatusException.class,()->service.records(admin,filter,null,0,10));
        assertThrows(ResponseStatusException.class,()->service.records(admin,filter,"UNKNOWN",1,10));
        assertThrows(ResponseStatusException.class,()->service.statements(admin,filter,"UNKNOWN",null,1,10));
        verifyNoInteractions(finance);
    }
    @Test void statementWithoutMediaBindingCannotFallBackToGlobalRecords() {
        var admin = user("ADMIN");
        when(finance.statement(new Scope(null,null,false,true),10)).thenReturn(Map.of("kind","PUBLISHER","memberId",7L,"period",day));
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.statementRecords(admin,10,1,10)).getStatusCode().value());
        verify(finance,never()).records(any(),any(),any(),anyInt(),anyInt());
    }
}
