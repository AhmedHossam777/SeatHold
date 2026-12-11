package com.example.seathold.checkout;

import com.example.seathold.common.exception.BusinessRuleException;
import com.example.seathold.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static com.example.seathold.checkout.CheckoutOrder.State.EXPIRED;
import static com.example.seathold.checkout.CheckoutOrder.State.PENDING;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
@RequiredArgsConstructor
public class CheckoutTransactions {
	private static final int PRICE_PER_SEAT = 2500;
	private final CheckoutOrderRepository repository;

	private static CheckoutOrder sameIntent(CheckoutOrder order, UUID holdId) {
		if (!order.getHoldId().equals(holdId)) {
			throw new BusinessRuleException(ErrorCode.DATA_CONFLICT, "The key or hold is already used, or the seats are " +
							"unavailable");
		}
		return order;
	}

	public CheckoutOrder begin(long customerId, UUID key, UUID holdId) {
		repository.lockOwnedHold(holdId, customerId).orElseThrow(() ->
						new ResponseStatusException(HttpStatus.NOT_FOUND, "Hold does not exist"));
		var replay = repository.findByCustomerIdAndClientKey(customerId, key);
		if (replay.isPresent()) {
			return sameIntent(replay.get(), holdId);
		}

		var seats = repository.lockHeldSeatStates(holdId);
		boolean active = repository.isHoldActive(holdId);
		if (active && (seats.isEmpty() || seats.stream().anyMatch(state -> !"OPEN".equals(state)))) {
			throw new BusinessRuleException(ErrorCode.DATA_CONFLICT, "The key or hold is already used, or the seats are " +
							"unavailable");
		}

		int seatCount = active ? seats.size() : 0;
		UUID orderId = UUID.randomUUID();
		var initialState = active ? PENDING : EXPIRED;
		int inserted = repository.insertIfAbsent(orderId, holdId, customerId, key,
						initialState.name(), seatCount, seatCount * PRICE_PER_SEAT);
		if (inserted == 0) {
			return sameIntent(repository.findByCustomerIdAndClientKey(customerId, key)
			                            .orElseThrow(() -> new BusinessRuleException(ErrorCode.DATA_CONFLICT, "The key or " +
							                            "hold is " +
							                            "already used, or the seats are " +
							                            "unavailable")), holdId);
		}

		if (active && repository.pinSeats(holdId) != seatCount) {
			throw new BusinessRuleException(ErrorCode.DATA_CONFLICT, "The key or hold is already used, or the seats are " +
							"unavailable");
		}
		return repository.findById(orderId).orElseThrow();
	}

	@Transactional(isolation = Isolation.READ_COMMITTED)
	public CheckoutOrder finish(UUID orderId, PaymentGateway.Reply reply) {
		var order = repository.lockOrder(orderId).orElseThrow();
		if (order.getState() != PENDING) {
			return order;
		}
		boolean paid = reply.approved();
		if (repository.resolveSeats(order.getHoldId(), paid) != order.getSeatCount()) {
			throw new IllegalStateException("Checkout inventory does not match the order");
		}
		order.applyPaymentResult(paid, reply.paymentRef());
		return order;
	}

}
