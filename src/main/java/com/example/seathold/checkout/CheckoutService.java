package com.example.seathold.checkout;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CheckoutService {
	private final CheckoutTransactions transactions;
	private final PaymentGateway payments;

	@PreAuthorize("hasRole('CUSTOMER')")
	@Transactional(propagation = Propagation.NEVER)
	public CheckoutResponse checkout(UUID key, CheckoutRequest input) {
		long customerId = Long.parseLong(
						SecurityContextHolder.getContext().getAuthentication().getName());
		var order = transactions.begin(customerId, key, input.holdId());
		if (order.getState() != CheckoutOrder.State.PENDING) {
			return CheckoutResponse.from(order);
		}
		var reply = payments.charge(order);
		return CheckoutResponse.from(reply.isPresent()
						? transactions.finish(order.getId(), reply.get()) : order);
	}
}
