package com.example.seathold.catalog.repository;

import com.example.seathold.catalog.entity.VenueRow;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<VenueRow, Long> {
}