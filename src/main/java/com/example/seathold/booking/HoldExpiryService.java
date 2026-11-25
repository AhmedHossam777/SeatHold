package com.example.seathold.booking;

import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class HoldExpiryService {
	private final Clock clock;
	private final BookingProperties bookingProperties;

	Instant expiresAt() {
		return clock.instant().plus(bookingProperties.holdDuration());

	}
}
