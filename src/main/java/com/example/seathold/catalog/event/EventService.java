package com.example.seathold.catalog.event;

import com.example.seathold.catalog.venue.VenueRepository;
import com.example.seathold.catalog.venue.VenueRow;
import com.example.seathold.common.dto.PageDto;
import com.example.seathold.common.exception.ResourceNotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class EventService {
	private final VenueRepository venueRepository;
	private final EventRepository eventRepository;
	private final EventWriteAccess writeAccess;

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
	public PageDto<EventResponseDto> list(String title, int page, int size) {
		Pageable pageable = PageDto.request(page, size);

		Page<EventRow> events;
		if (title == null || title.isBlank()) {
			events = eventRepository.findAll(pageable);
		} else {
			events = eventRepository.findByTitleContainingIgnoreCase((title.strip()), pageable);
		}

		return PageDto.from(events.map(EventResponseDto::from));
	}

	@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
	public EventResponseDto create(EventRequestDto dto, long ownerId) {
		VenueRow venue = venueRepository.findById(dto.venueId())
		                                .orElseThrow(() -> new ResourceNotFoundException("venue", dto.venueId()));
		EventRow event = new EventRow(dto.title(), dto.startAt(), venue, ownerId);
		return EventResponseDto.from(eventRepository.save(event));
	}

	@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
	public EventResponseDto update(EventRequestDto dto, Long id, JwtAuthenticationToken caller) {
		EventRow event = writeAccess.require(id, caller);
		VenueRow venue = venueRepository.findById(dto.venueId())
		                                .orElseThrow(() -> new ResourceNotFoundException("venue", dto.venueId()));

		event.updateDetails(dto.title(), dto.startAt(), venue);
		return EventResponseDto.from(event);
	}

	@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
	public void delete(Long id, JwtAuthenticationToken caller) {
		EventRow eventRow = writeAccess.require(id, caller);
		eventRepository.delete(eventRow);
	}

}
