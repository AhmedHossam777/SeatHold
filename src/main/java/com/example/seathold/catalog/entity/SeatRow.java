package com.example.seathold.catalog.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "seats")
public class SeatRow extends CatalogRow {
	@Column(nullable = false, length = 30)
	String label;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "event_id")
	EventRow event;
}
