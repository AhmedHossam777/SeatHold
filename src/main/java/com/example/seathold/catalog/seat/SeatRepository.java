package com.example.seathold.catalog.seat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SeatRepository extends JpaRepository<SeatRow, Long> {
	Optional<SeatRow> findByIdAndEvent_Id(Long id, Long eventId);

	Page<SeatRow> findByEvent_Id(Long eventId, Pageable pageable);

	// this is a plain query with no locks, other transaction can see and modify this seats
	@Query(value = "select * from seats where event_id=:event and id in (:ids) order by id",
					nativeQuery = true)
	List<SeatRow> readForHold(@Param("event") long event, @Param("ids") List<Long> ids);

	// *for update*: make a Pessimistic lock, no other clients can access or modify this seats
	@Query(value = "select * from seats where event_id=:event and id in (:ids) order by id for update",
					nativeQuery = true)
	List<SeatRow> lockForHold(@Param("event") long event, @Param("ids") List<Long> ids);

	//? this is like the one above, but this will skip the already locked seats rows
	@Query(value = "select * from seats where event_id=:event and id in (:ids) order by id for update skip locked",
					nativeQuery = true)
	List<SeatRow> skipForHold(@Param("event") long event, @Param("ids") List<Long> ids);

	@Query(value = "select count(*) from seats where event_id=:event and id in (:ids)", nativeQuery = true)
	long countRequested(@Param("event") long event, @Param("ids") List<Long> ids);

	// this is to make sure that there is no another cleanup running
	@Query(value = "select pg_try_advisory_xact_lock(50420501)", nativeQuery = true)
	boolean tryCleanupLock();

	// this selected only unlocked seats and update it's holdId to be null as we need to release the hold, also we
	// increment that version because hibernate will not do that for us
	@Modifying
	@Query(value = """
					WITH expired AS (
					    SELECT s.id, s.hold_id
					    FROM seats s JOIN seat_hold h ON h.id = s.hold_id
					    WHERE h.expires_at <= statement_timestamp() AND s.checkout_state = 'OPEN'
					    ORDER BY s.id
					    LIMIT 200
					    FOR UPDATE OF s SKIP LOCKED
					)
					UPDATE seats s SET hold_id = NULL, version = s.version + 1
					FROM expired e
					WHERE s.id = e.id AND s.hold_id = e.hold_id AND s.checkout_state = 'OPEN'
					""", nativeQuery = true)
	int releaseExpiredBatch();

	// this checks if there is any expired seats holds
	@Query(value = """
					select exists(select 1 from seat_hold h join seats s on s.hold_id=h.id
					              where h.expires_at <= statement_timestamp() and s.checkout_state = 'OPEN')
					""", nativeQuery = true)
	boolean hasExpiredSeats();
}