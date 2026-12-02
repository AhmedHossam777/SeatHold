package com.example.seathold.catalog.event;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import com.example.seathold.common.dto.PageDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {
	private final EventService eventService;

	@SecurityRequirement(name = "bearerAuth")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public EventResponseDto create(@Valid @RequestBody EventRequestDto input, JwtAuthenticationToken caller) {
		return eventService.create(input, Long.parseLong(caller.getToken().getSubject()));
	}

	@GetMapping
	public PageDto<EventResponseDto> list(
					@RequestParam(required = false) String title,
					@RequestParam(defaultValue = "0") @Min(0) int page,
					@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return eventService.list(title, page, size);
	}

	@GetMapping("/{id}")
	public EventResponseDto get(@PathVariable long id) {
		return eventService.getById(id);
	}

	@SecurityRequirement(name = "bearerAuth")
	@PutMapping("/{id}")
	public EventResponseDto update(@PathVariable long id, @Valid @RequestBody EventRequestDto input, JwtAuthenticationToken caller) {
		return eventService.update(input, id, caller);
	}

	@SecurityRequirement(name = "bearerAuth")
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id, JwtAuthenticationToken caller) {
		eventService.delete(id, caller);

		return ResponseEntity.noContent().build();
	}
}
