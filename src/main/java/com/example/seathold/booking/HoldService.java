package com.example.seathold.booking;

import com.example.seathold.auth.Account;
import com.example.seathold.auth.AccountRepository;
import com.example.seathold.catalog.event.EventRepository;
import com.example.seathold.catalog.event.EventRow;
import com.example.seathold.catalog.seat.SeatRepository;
import com.example.seathold.catalog.seat.SeatRow;
import com.example.seathold.common.exception.BusinessRuleException;
import com.example.seathold.common.exception.ErrorCode;
import com.example.seathold.common.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class HoldService {
	private final SeatRepository seatRepository;
	private final HoldRowRepository holdRowRepository;
	private final EventRepository eventRepository;
	private final AccountRepository accountRepository;
	private final Mode mode;
	private final Duration duration;

	public HoldService(SeatRepository seats, AccountRepository accountRepository, HoldRowRepository holds,
	                   EventRepository eventRepository,
	                   @Value("${booking.lock-mode:PESSIMISTIC}") Mode mode,
	                   @Value("${booking.hold-duration:5m}") Duration duration) {
		this.seatRepository = seats;
		this.holdRowRepository = holds;
		this.mode = mode;
		this.duration = duration;
		this.eventRepository = eventRepository;
		this.accountRepository = accountRepository;
	}

	@PreAuthorize("hasRole('CUSTOMER')")
	@Transactional(isolation = Isolation.READ_COMMITTED)
	public HoldResponse create(long eventId, HoldRequest holdRequest) {
		EventRow event = eventRepository
						.findById(eventId)
						.orElseThrow(() -> new ResourceNotFoundException("event", eventId));

		// make sure that there is no duplicated seatIds
		var seatIds = holdRequest.seatIds().stream().distinct().toList();
		if (seatIds.size() != holdRequest.seatIds().size()) {
			throw new BusinessRuleException(ErrorCode.VALIDATION_FAILED, "Duplicate seat id");
		}

		// decide which locking mode you will use, then make the creation hold operation based on that
		List<SeatRow> rows = switch (mode) {
			case OPTIMISTIC -> seatRepository.readForHold(eventId, seatIds);
			case PESSIMISTIC -> seatRepository.lockForHold(eventId, seatIds);
			case SKIP_LOCKED -> seatRepository.skipForHold(eventId, seatIds);
		};

		// throw proper exception if we got fewer seats that was requested to get held!
		if (rows.size() != seatIds.size()) {
			// the count request can count all rows even the locked rows, so here we just try to send the proper exception
			// as if we go fewer rows because some are locked then we need to throw a conflict exception and if nor then
			// throw not found one
			if (mode == Mode.SKIP_LOCKED && seatRepository.countRequested(eventId, seatIds) == seatIds.size()) {
				throw new BusinessRuleException(ErrorCode.CONCURRENT_MODIFICATION, "Requested seats are unavailable");
			}
			throw new ResourceNotFoundException("seat");
		}

		// check if any of the eats gor holdId, make sure that they are not held
		Instant now = holdRowRepository.databaseTime();
		for (SeatRow row : rows) {
			if (row.getHoldRow() != null && holdRowRepository.existsByIdAndExpiresAtAfter(row.getHoldRow().getId(), now)) {
				throw new BusinessRuleException(ErrorCode.CONCURRENT_MODIFICATION, "Requested seats are unavailable");
			}
		}

		long customerId = Long.parseLong(SecurityContextHolder.getContext().getAuthentication().getName());
		Account customer = accountRepository.getReferenceById(customerId);

		var hold = holdRowRepository.save(
						new HoldRow(customer, event, now.plus(duration))
		);

		for (SeatRow seatRow : rows) {
			hold.claim(seatRow);
		}

		return new HoldResponse(hold.id, seatIds, hold.expiresAt);
	}

	public enum Mode {PESSIMISTIC, OPTIMISTIC, SKIP_LOCKED}
}
