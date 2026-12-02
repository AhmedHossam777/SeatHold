package com.example.seathold.catalog.seat;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import com.example.seathold.common.dto.PageDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events/{eventId}/seats")
@RequiredArgsConstructor
public class SeatMapController {
	private final SeatService seats;

	@SecurityRequirement(name = "bearerAuth")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public SeatResponseDto create(@PathVariable long eventId, @Valid @RequestBody SeatRequestDto input,
	                              JwtAuthenticationToken caller) {
		return seats.create(eventId, input, caller);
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

	@SecurityRequirement(name = "bearerAuth")
	@PutMapping("/{id}")
	public SeatResponseDto update(@PathVariable long eventId, @PathVariable long id,
	                              @Valid @RequestBody SeatRequestDto input, JwtAuthenticationToken caller) {
		return seats.update(eventId, id, input, caller);
	}

	@SecurityRequirement(name = "bearerAuth")
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long eventId, @PathVariable long id, JwtAuthenticationToken caller) {
		seats.delete(eventId, id, caller);
	}
}
