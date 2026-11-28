package com.example.seathold.catalog.controller;

import com.example.seathold.catalog.dto.EventRequestDto;
import com.example.seathold.catalog.dto.EventResponseDto;
import com.example.seathold.catalog.service.EventService;
import com.example.seathold.common.dto.PageDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {
	private final EventService eventService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public EventResponseDto create(@Valid @RequestBody EventRequestDto input) {
		return eventService.create(input);
	}

	@GetMapping
	public PageDto<EventResponseDto> list(@RequestParam(defaultValue = "0") @Min(0) int page,
	                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return eventService.list(page, size);
	}

	@GetMapping("/{id}")
	public EventResponseDto get(@PathVariable long id) {
		return eventService.getById(id);
	}

	@PutMapping("/{id}")
	public EventResponseDto update(@PathVariable long id, @Valid @RequestBody EventRequestDto input) {
		return eventService.update(input, id);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		eventService.delete(id);

		return ResponseEntity.noContent().build();
	}
}
