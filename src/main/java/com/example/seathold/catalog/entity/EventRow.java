package com.example.seathold.catalog.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

@Entity
@Table(name = "events")
public class EventRow extends CatalogRow {
	@Column(nullable = false, length = 120)
	String title;

	@Column(name = "starts_at", nullable = false)
	Instant startAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venue_id")
	VenueRow venue;
}
