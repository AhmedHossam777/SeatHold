package com.example.seathold.booking;

import com.example.seathold.auth.Account;
import com.example.seathold.catalog.event.EventRow;
import com.example.seathold.catalog.seat.SeatRow;
import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Entity
@Table(name = "seat_hold")
public class HoldRow {
	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	UUID id;

	@Column(name = "expires_at")
	Instant expiresAt;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Account customer;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "event_id", nullable = false)
	private EventRow event;

	@OneToMany(mappedBy = "currentHold", fetch = FetchType.LAZY)
	private List<SeatRow> heldSeats = new ArrayList<>();

	protected HoldRow() {}

	public HoldRow(Account customer, EventRow event, Instant expiresAt) {
		this.customer = customer;
		this.event = event;
		this.expiresAt = expiresAt;
	}

	public void claim(SeatRow seat) {
		seat.setHoldId(this);
		heldSeats.add(seat);
	}
}
