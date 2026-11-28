package com.example.seathold.catalog.event;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<EventRow, Long> {
}