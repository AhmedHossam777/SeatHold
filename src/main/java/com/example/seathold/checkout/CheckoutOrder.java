package com.example.seathold.checkout;

import jakarta.persistence.*;
import lombok.Getter;

import java.util.UUID;

@Entity
@Table(name = "checkout_order")
@Getter
public class CheckoutOrder {
	@Id
	private UUID id;
	@Column(name = "hold_id", nullable = false, updatable = false)
	private UUID holdId;
	@Column(name = "customer_id", nullable = false, updatable = false)
	private long customerId;
	@Column(name = "client_key", nullable = false, updatable = false)
	private UUID clientKey;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private State state;
	@Column(name = "seats_count", nullable = false, updatable = false)
	private int seatCount;
	@Column(name = "amount_cents", nullable = false, updatable = false)
	private int amountCents;
	@Column(name = "payment_ref")
	private UUID paymentRef;

	public void applyPaymentResult(boolean approved, UUID reference) {
		if (state != State.PENDING) throw new IllegalStateException("only pending orders can be resolved");

		if (approved == (reference == null)) {
			throw new IllegalArgumentException("Payment reference must match the decision");
		}

		state = approved ? State.PAID : State.FAILED;
		paymentRef = reference;
	}

	public enum State {PENDING, PAID, FAILED, EXPIRED}
}
