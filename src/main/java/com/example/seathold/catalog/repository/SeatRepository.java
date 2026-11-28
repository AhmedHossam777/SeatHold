package com.example.seathold.catalog.repository;

import com.example.seathold.catalog.entity.SeatRow;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SeatRepository extends JpaRepository<SeatRow, Long> {
	Optional<SeatRow> findByIdAndEvent_Id(Long id, Long eventId);

	Page<SeatRow> findByEvent_Id(Long eventId, Pageable pageable);
}