package com.example.seathold.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.UUID;

public interface HoldRowRepository extends JpaRepository<HoldRow, UUID> {
	boolean existsByIdAndExpiresAtAfter(UUID id, Instant expiresAtAfter);

	@Query(value = "select clock_timestamp()", nativeQuery = true)
	Instant databaseTime();
}