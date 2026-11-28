package com.example.seathold.catalog.controller;

import com.example.seathold.catalog.dto.SeatRequestDto;
import com.example.seathold.catalog.dto.SeatResponseDto;
import com.example.seathold.catalog.service.SeatService;
import com.example.seathold.common.dto.PageDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events/{eventId}/seats")
@RequiredArgsConstructor
public class SeatMapController {
	private final SeatService seats;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public SeatResponseDto create(@PathVariable long eventId, @Valid @RequestBody SeatRequestDto input) {
		return seats.create(eventId, input);
	}

	@GetMapping
	public PageDto<SeatResponseDto> list(@PathVariable long eventId,
	                                     @RequestParam(defaultValue = "0") @Min(0) int page,
	                                     @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return seats.list(eventId, page, size);
	}

	@GetMapping("/{id}")
	public SeatResponseDto get(@PathVariable long eventId, @PathVariable long id) {
		return seats.get(eventId, id);
	}

	@PutMapping("/{id}")
	public SeatResponseDto update(@PathVariable long eventId, @PathVariable long id,
	                              @Valid @RequestBody SeatRequestDto input) {
		return seats.update(eventId, id, input);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long eventId, @PathVariable long id) {
		seats.delete(eventId, id);
	}
}
