package com.example.seathold.booking;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@ConfigurationProperties("booking")
record BookingProperties(Duration holdDuration) {
	BookingProperties {
		if (holdDuration == null || holdDuration.isZero() || holdDuration.isNegative()) {
			throw new IllegalArgumentException("booking.hold-duration must be positive");
		}
	}
}