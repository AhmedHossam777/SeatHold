package com.example.seathold.checkout;

import java.util.UUID;

public record CheckoutResponse(UUID orderId, CheckoutOrder.State state, int amountCents,
                               String currency, UUID paymentRef) {
	static CheckoutResponse from(CheckoutOrder row) {
		return new CheckoutResponse(row.getId(), row.getState(), row.getAmountCents(), "USD", row.getPaymentRef());
	}
}