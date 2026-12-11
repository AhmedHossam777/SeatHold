package com.example.seathold.catalog.seat;

import com.example.seathold.booking.HoldRow;
import com.example.seathold.catalog.event.EventRow;
import com.example.seathold.catalog.shared.CatalogRow;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "seats")
@Getter
public class SeatRow extends CatalogRow {
	@Column(nullable = false, length = 30)
	private String label;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "event_id", nullable = false)
	private EventRow event;

	@Version
	private Long version;

	@Setter
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "hold_id")
	private HoldRow holdRow;

	@Column(name = "checkout_state", insertable = false, updatable = false)
	private String checkoutState;

	protected SeatRow() {
	}

	public SeatRow(String label, EventRow event) {
		relabel(label);
		this.event = event;
	}

	public void relabel(String label) {
		this.label = label.strip();
	}

	public boolean canBeHeld() {
		return "OPEN".equals(checkoutState);
	}
}
