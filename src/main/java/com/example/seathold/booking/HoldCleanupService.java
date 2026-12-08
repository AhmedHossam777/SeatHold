package com.example.seathold.booking;

import com.example.seathold.catalog.seat.SeatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HoldCleanupService {
	private final SeatRepository seatRepository;

	@Transactional
	public void clean() {
		if (!seatRepository.tryCleanupLock() || !seatRepository.hasExpiredSeats()) return;
		seatRepository.releaseExpiredBatch();
	}
}
