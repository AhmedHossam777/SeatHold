package com.example.seathold.catalog.service;

import com.example.seathold.catalog.dto.EventRequestDto;
import com.example.seathold.catalog.dto.EventResponseDto;
import com.example.seathold.catalog.entity.EventRow;
import com.example.seathold.catalog.entity.VenueRow;
import com.example.seathold.catalog.repository.EventRepository;
import com.example.seathold.catalog.repository.VenueRepository;
import com.example.seathold.common.dto.PageDto;
import com.example.seathold.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class EventService {
	private final VenueRepository venueRepository;
	private final EventRepository eventRepository;

	private EventRow required(long id) {
		return eventRepository.findById(id).orElseThrow(() ->
						new ResourceNotFoundException("event", id));
	}

	@Transactional(readOnly = true)
	public EventResponseDto getById(Long id) {
		EventRow event = required(id);
		return EventResponseDto.from(event);
	}

	@Transactional(readOnly = true)
	public PageDto<EventResponseDto> list(int page, int size) {
		Page<EventRow> events = eventRepository.findAll(PageDto.request(page, size));
		return PageDto.from(events.map(EventResponseDto::from));
	}

	public EventResponseDto create(EventRequestDto dto) {
		VenueRow venue = venueRepository.findById(dto.venueId())
		                                .orElseThrow(() -> new ResourceNotFoundException("venue", dto.venueId()));
		EventRow event = new EventRow(dto.title(), dto.startAt(), venue);
		return EventResponseDto.from(eventRepository.save(event));
	}

	public EventResponseDto update(EventRequestDto dto, Long id) {
		VenueRow venue = venueRepository.findById(dto.venueId())
		                                .orElseThrow(() -> new ResourceNotFoundException("venue", dto.venueId()));

		EventRow event = required(id);
		event.updateDetails(dto.title(), dto.startAt(), venue);
		return EventResponseDto.from(event);
	}

	public void delete(Long id) {
		EventRow eventRow = required(id);
		eventRepository.delete(eventRow);
	}

}
