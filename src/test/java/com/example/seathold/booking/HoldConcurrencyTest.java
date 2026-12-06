package com.example.seathold.booking;

import com.example.seathold.common.exception.BusinessRuleException;
import com.example.seathold.common.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "booking.lock-mode=PESSIMISTIC")
class HoldConcurrencyTest extends HoldRace {}
@SpringBootTest(properties = "booking.lock-mode=OPTIMISTIC")
class OptimisticHoldConcurrencyTest extends HoldRace {}
@SpringBootTest(properties = "booking.lock-mode=SKIP_LOCKED")
class SkipLockedHoldConcurrencyTest extends HoldRace {}

abstract class HoldRace {
    @Autowired HoldService service;
    @Autowired JdbcTemplate jdbc;

    @Test
    void overlappingClaimsCommitExactlyOneCompleteHold() throws Exception {
        var workers = Executors.newFixedThreadPool(2);
        long first = account("CUSTOMER");
        long second = account("CUSTOMER");
        long owner = account("ORGANIZER");
        long venue = id("insert into venues(name,created_at,updated_at) values ('race',now(),now()) returning id");
        long event = id("insert into events(title,venue_id,owner_id,starts_at,created_at,updated_at) values ('race',?,?,now(),now(),now()) returning id", venue, owner);
        try {
            long shared = seat(event, "shared");
            long a = seat(event, "A");
            long b = seat(event, "B");
            var start = new CyclicBarrier(2);
            var left = workers.submit(() -> claim(first, event, List.of(a, shared), start));
            var right = workers.submit(() -> claim(second, event, List.of(shared, b), start));
            UUID l = left.get(20, TimeUnit.SECONDS);
            UUID r = right.get(20, TimeUnit.SECONDS);
            assertNotEquals(l == null, r == null, "Exactly one claim should succeed");
            UUID winner = l == null ? r : l;
            assertEquals(List.of(winner), jdbc.queryForList("select id from seat_hold where event_id=?", UUID.class, event));
            assertEquals(l == null ? second : first, id("select customer_id from seat_hold where id=?", winner));
            assertEquals(List.of(shared, l == null ? b : a), jdbc.queryForList(
                    "select id from seats where hold_id=? order by id", Long.class, winner));
            assertNull(jdbc.queryForObject("select hold_id from seats where id=?", UUID.class, l == null ? a : b));
        } finally {
            workers.shutdownNow();
            workers.awaitTermination(20, TimeUnit.SECONDS);
            jdbc.update("delete from events where id=?", event);
            jdbc.update("delete from venues where id=?", venue);
            jdbc.update("delete from app_account where id in (?,?,?)", first, second, owner);
        }
    }

    private UUID claim(long customer, long event, List<Long> seats, CyclicBarrier start) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                Long.toString(customer), null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))));
        try {
            start.await(10, TimeUnit.SECONDS);
            return service.create(event, new HoldRequest(seats)).holdId();
        } catch (BusinessRuleException ex) {
            assertEquals(ErrorCode.CONCURRENT_MODIFICATION, ex.getErrorCode());
            return null;
        } catch (OptimisticLockingFailureException ex) {
            return null;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private long account(String role) {
        return id("insert into app_account(email,password_hash,role) values (?,'unused',?) returning id",
                UUID.randomUUID() + "@example.test", role);
    }

    private long seat(long event, String label) {
        return id("insert into seats(event_id,label,created_at,updated_at) values (?,?,now(),now()) returning id", event, label);
    }

    private long id(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
