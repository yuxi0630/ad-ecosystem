package com.ecommerce.service;

import com.ecommerce.dao.*;
import com.ecommerce.model.Product;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class FavoriteService {
    private final JdbcTemplate db;
    private final UserDao users;
    private final ProductDao products;
    private final PlatformClient platform;
    public FavoriteService(JdbcTemplate db,UserDao users,ProductDao products,PlatformClient platform) {
        this.db=db;this.users=users;this.products=products;this.platform=platform;
    }
    private long consumer(String username) {
        var account=users.find(username);
        if(account==null || !account.loginEnabled()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"请登录");
        if(!account.user().role().equals("CONSUMER")) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"仅商城会员可以收藏商品");
        return account.user().id();
    }
    public List<Product> list(String username) {return products.favorites(consumer(username));}
    public boolean contains(String username,long product) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM product_favorites WHERE user_id=? AND product_id=? AND active)",Boolean.class,consumer(username),product));
    }
    @Transactional
    public void save(String username,long product) {
        long user=consumer(username);
        if(products.visible(product)==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"商品不存在或已下架");
        var authorization=users.advertisingAuthorization(username);
        UUID subject=authorization.allowed() && !authorization.pending()?users.advertisingSubject(username):null;
        // Repeated saves are idempotent; changing state gets a newer synchronization version.
        db.update("""
            INSERT INTO product_favorites(user_id,product_id,event_id,account_subject,consent_version,interest_active)
            VALUES(?,?,?,?,?,?) ON CONFLICT(user_id,product_id) DO UPDATE
            SET active=true,saved_at=now(),created_at=now(),state_version=product_favorites.state_version+1,
                account_subject=COALESCE(excluded.account_subject,product_favorites.account_subject),interest_active=excluded.interest_active,
                consent_version=CASE WHEN excluded.account_subject IS NULL THEN product_favorites.consent_version ELSE excluded.consent_version END,
                attempts=0,reported_at=NULL,next_attempt_at=now()
            WHERE NOT product_favorites.active
            """,user,product,UUID.randomUUID(),subject,subject==null?0:authorization.version(),subject!=null);
    }
    public void remove(String username,long product) {
        db.update("UPDATE product_favorites SET active=false,interest_active=false,state_version=state_version+1,attempts=0,reported_at=NULL,next_attempt_at=now() WHERE user_id=? AND product_id=? AND active",consumer(username),product);
    }
    public record Event(UUID eventId,long productId,OffsetDateTime timestamp,UUID accountSubject,long accountConsentVersion,long stateVersion,boolean active) {}
    @Scheduled(fixedDelay=5000)
    public void flush() { sendPending(null,null); }

    public void synchronize(String username,long product) { sendPending(consumer(username),product); }

    private void sendPending(Long user,Long product) {
        var pending=db.query("""
            SELECT f.* FROM product_favorites f JOIN users u ON u.id=f.user_id JOIN products p ON p.id=f.product_id
            WHERE f.reported_version<f.state_version AND f.account_subject IS NOT NULL AND f.next_attempt_at<=now()
                AND (NOT f.interest_active OR (f.active AND f.created_at>now()-interval '30 days' AND p.status='ON_SHELF'
                    AND u.ad_subject=f.account_subject AND u.advertising_allowed AND u.login_enabled
                    AND u.registration_contact_published AND u.advertising_version=f.consent_version))
                AND (?::bigint IS NULL OR f.user_id=?) AND (?::bigint IS NULL OR f.product_id=?)
            ORDER BY f.next_attempt_at LIMIT 20
            """,(rs,row)->new Event(rs.getObject("event_id",UUID.class),rs.getLong("product_id"),
                rs.getObject("created_at",OffsetDateTime.class),rs.getObject("account_subject",UUID.class),
                rs.getLong("consent_version"),rs.getLong("state_version"),rs.getBoolean("interest_active")),user,user,product,product);
        for(var event:pending) {
            if(event.active() && !users.accountAuthorized(event.accountSubject(),event.accountConsentVersion())) continue;
            try {
                platform.call("POST","/api/site/events/favorite",event);
                db.update("UPDATE product_favorites SET reported_at=now(),reported_version=? WHERE event_id=? AND state_version=?",event.stateVersion(),event.eventId(),event.stateVersion());
            } catch(ResponseStatusException error) {
                db.update("UPDATE product_favorites SET attempts=LEAST(attempts+1,1000000),next_attempt_at=now()+LEAST(300,5*power(2,LEAST(attempts,6)))*interval '1 second' WHERE event_id=? AND state_version=?",event.eventId(),event.stateVersion());
            }
        }
    }
}
