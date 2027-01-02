package com.adecosystem.security;

import java.time.*;
import java.util.Objects;
import java.util.function.IntSupplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Persistent per-account lockout and revocation versions, scoped to this site's database. */
public final class AccountSecurity {
    public record Stamp(long accountId,long version) {}
    public record Attempt(boolean locked,long retryAfterSeconds,int failures) {}
    public static final class ExpiredSession extends RuntimeException {}
    private final JdbcTemplate db;
    private final TransactionTemplate transaction;
    private final String table;
    private final Clock clock;
    public AccountSecurity(JdbcTemplate db,PlatformTransactionManager manager,String table,Clock clock) {
        if(!table.equals("accounts") && !table.equals("users")) throw new IllegalArgumentException("Unsupported account table");
        this.db=db;this.transaction=new TransactionTemplate(manager);this.table=table;this.clock=clock;
    }
    public Stamp stamp(String username) { return stamp(username,""); }
    private Stamp stamp(String username,String lock) {
        return db.query("SELECT id,security_version FROM "+table+" WHERE username=?"+lock,
            (rs,row)->new Stamp(rs.getLong(1),rs.getLong(2)),username).stream().findFirst().orElse(null);
    }
    public Attempt login(String username,IntSupplier authenticate) {
        return transaction.execute(status -> {
            var now=OffsetDateTime.now(clock);
            db.update("INSERT INTO login_attempts(username,last_attempt_at) VALUES(?,?) ON CONFLICT DO NOTHING",username,now);
            var row=db.queryForMap("SELECT failures,locked_until FROM login_attempts WHERE username=? FOR UPDATE",username);
            var until=db.queryForObject("SELECT locked_until FROM login_attempts WHERE username=?",OffsetDateTime.class,username);
            if(until!=null && now.isBefore(until)) return new Attempt(true,Math.max(1,(Duration.between(now,until).toMillis()+999)/1000),5);
            int failures=until==null?((Number)row.get("failures")).intValue():0;
            // Serialize password verification with password updates for the same account.
            stamp(username," FOR UPDATE");
            int result=authenticate.getAsInt();
            if(result>=200 && result<300) {
                db.update("DELETE FROM login_attempts WHERE username=?",username);
                return new Attempt(false,0,0);
            }
            if(result==401) {
                failures++;
                boolean locked=failures>=5;
                db.update("UPDATE login_attempts SET failures=?,locked_until=?,last_attempt_at=? WHERE username=?",
                    failures,locked?now.plusMinutes(10):null,now,username);
                return new Attempt(locked,locked?600:0,failures);
            }
            return new Attempt(false,0,0);
        });
    }
    public boolean changePassword(String username,Stamp session,IntSupplier change) {
        return Boolean.TRUE.equals(transaction.execute(status -> {
            var current=stamp(username," FOR UPDATE");
            if(current==null || !Objects.equals(current,session)) throw new ExpiredSession();
            int result=change.getAsInt();
            if(result<200 || result>=300) { status.setRollbackOnly();return false; }
            db.update("UPDATE "+table+" SET security_version=security_version+1 WHERE id=?",current.accountId());
            return true;
        }));
    }
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=3600000,initialDelay=3600000)
    public void expireAttempts() {
        db.update("DELETE FROM login_attempts WHERE last_attempt_at<? AND (locked_until IS NULL OR locked_until<=?)",
            OffsetDateTime.now(clock).minusDays(1),OffsetDateTime.now(clock));
    }
}
