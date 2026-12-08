package com.example.seathold.booking;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HoldCleanupJob {
	private final HoldCleanupService holdCleanupService;

	@Scheduled(fixedDelayString = "${booking.cleanup-delay-ms:5000}")
	public void tick() {
		holdCleanupService.clean();
	}
}
