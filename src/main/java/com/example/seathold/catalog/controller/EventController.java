package com.example.seathold.catalog.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@Validated
@RequestMapping("/events")
public class EventController {
	private final CatalogStore<Event> store = new CatalogStore<>("event");
	private final VenueController venues;

	public EventController(VenueController venues) {
		this.venues = venues;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Event create(@Valid @RequestBody Input input) {
		venues.get(input.venueId());
		return store.create(id -> new Event(id, input.title().strip(), input.venueId(), input.startsAt()));
	}

	@GetMapping("/{id}")
	public Event get(@PathVariable long id) {
		return store.get(id);
	}

	@PutMapping("/{id}")
	public Event update(@PathVariable long id, @Valid @RequestBody Input input) {
		venues.get(input.venueId());
		return store.replace(id, new Event(id, input.title().strip(), input.venueId(), input.startsAt()));
	}

	@GetMapping
	public CatalogStore.Page<Event> list(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
	                                     @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return store.page(page, size);
	}

	public record Input(@NotBlank @Size(max = 120) String title, @Positive long venueId, @NotNull Instant startsAt) {}

	public record Event(long id, String title, long venueId, Instant startsAt) {}
}
