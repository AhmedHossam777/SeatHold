package com.example.seathold.catalog.repository;

import com.example.seathold.catalog.entity.EventRow;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<EventRow, Long> {
}