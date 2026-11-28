package com.example.seathold.catalog.service;

import com.example.seathold.catalog.dto.SeatRequestDto;
import com.example.seathold.catalog.dto.SeatResponseDto;
import com.example.seathold.catalog.entity.EventRow;
import com.example.seathold.catalog.entity.SeatRow;
import com.example.seathold.catalog.repository.EventRepository;
import com.example.seathold.catalog.repository.SeatRepository;
import com.example.seathold.common.dto.PageDto;
import com.example.seathold.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SeatService {
	private final EventRepository events;
	private final SeatRepository seats;

	private EventRow requiredEvent(long eventId) {
		return events.findById(eventId)
				.orElseThrow(() -> new ResourceNotFoundException("event", eventId));
	}

	private SeatRow requiredSeat(long eventId, long id) {
		requiredEvent(eventId);
		return seats.findByIdAndEvent_Id(id, eventId)
				.orElseThrow(() -> new ResourceNotFoundException("seat", id));
	}

	public SeatResponseDto create(long eventId, SeatRequestDto input) {
		SeatRow seat = new SeatRow(input.label(), requiredEvent(eventId));
		return SeatResponseDto.from(seats.save(seat));
	}

	@Transactional(readOnly = true)
	public PageDto<SeatResponseDto> list(long eventId, int page, int size) {
		requiredEvent(eventId);
		return PageDto.from(seats.findByEvent_Id(eventId, PageDto.request(page, size))
				.map(SeatResponseDto::from));
	}

	@Transactional(readOnly = true)
	public SeatResponseDto get(long eventId, long id) {
		return SeatResponseDto.from(requiredSeat(eventId, id));
	}

	public SeatResponseDto update(long eventId, long id, SeatRequestDto input) {
		SeatRow seat = requiredSeat(eventId, id);
		seat.relabel(input.label());
		return SeatResponseDto.from(seat);
	}

	public void delete(long eventId, long id) {
		seats.delete(requiredSeat(eventId, id));
	}
}
