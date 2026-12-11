package com.example.seathold.checkout;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class CheckoutController {
	private final CheckoutService checkoutService;

	@PostMapping
	public ResponseEntity<CheckoutResponse> checkout(
					@RequestHeader("Idempotency-Key") UUID key, @Valid @RequestBody CheckoutRequest input) {
		var order = checkoutService.checkout(key, input);
		return ResponseEntity.status(order.state() == CheckoutOrder.State.PENDING
						? HttpStatus.ACCEPTED : HttpStatus.OK).body(order);
	}
}
