package com.example.seathold.booking;

import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Profile("dev")
public record BookingDiagnostics(BookingProperties bookingProperties) implements ApplicationRunner {

	@Override
	public void run(@NonNull ApplicationArguments args) throws Exception {
		log.info("Hold duration in seconds = {}", bookingProperties.holdDuration().toSeconds());
	}
}
