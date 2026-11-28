package com.example.seathold.catalog.event;

import com.example.seathold.catalog.shared.CatalogRow;
import com.example.seathold.catalog.venue.VenueRow;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

@Entity
@Table(name = "events")
@Getter
public class EventRow extends CatalogRow {
	@Column(nullable = false, length = 120)
	private String title;

	@Column(name = "starts_at", nullable = false)
	private Instant startAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venue_id")
	private VenueRow venue;

	protected EventRow() {
	}

	public EventRow(String title, Instant startAt, VenueRow venue) {
		updateDetails(title, startAt, venue);
	}

	public void updateDetails(String title, Instant startAt, VenueRow venue) {
		this.title = title.strip();
		this.startAt = startAt;
		this.venue = venue;
	}
}
