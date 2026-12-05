package com.example.seathold.catalog.seat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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
}