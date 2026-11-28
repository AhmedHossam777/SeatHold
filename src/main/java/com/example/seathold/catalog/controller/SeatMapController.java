package com.example.seathold.catalog.controller;

import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

import com.example.seathold.common.exception.DuplicateResourceException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/events/{eventId}/seats")
public class SeatMapController {
	private final Map<Long, SeatMap> maps = new HashMap<>();
	private final EventController events;

	public SeatMapController(EventController events) {
		this.events = events;
	}

	private synchronized SeatMap map(long eventId) {
		events.get(eventId);
		return maps.computeIfAbsent(eventId, key -> new SeatMap());
	}

	private void reserveLabel(SeatMap map, String label) {
		if (!map.labels.add(label)) {
			throw new DuplicateResourceException("Seat", "label", label);
		}
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Seat create(@PathVariable long eventId, @Valid @RequestBody Input input) {
		SeatMap map = map(eventId);
		String label = input.label().strip();
		synchronized (map) {
			reserveLabel(map, label);
			return map.seats.create(id -> new Seat(id, label));
		}
	}

	@GetMapping("/{id}")
	public Seat get(@PathVariable long eventId, @PathVariable long id) {
		return map(eventId).seats.get(id);
	}

	@PutMapping("/{id}")
	public Seat update(@PathVariable long eventId, @PathVariable long id,
	                   @Valid @RequestBody Input input) {
		SeatMap map = map(eventId);
		String label = input.label().strip();
		synchronized (map) {
			Seat old = map.seats.get(id);
			if (!old.label().equals(label)) {
				reserveLabel(map, label);
				map.labels.remove(old.label());
			}
			return map.seats.replace(id, new Seat(id, label));
		}
	}

	@GetMapping
	public CatalogStore.Page<Seat> list(@PathVariable long eventId,
	                                    @RequestParam(defaultValue = "0") int page,
	                                    @RequestParam(defaultValue = "20") int size) {
		return map(eventId).seats.page(page, size);
	}

	public record Input(@NotBlank @Size(max = 30) String label) {}

	public record Seat(long id, String label) {}

	private static class SeatMap {
		final CatalogStore<Seat> seats = new CatalogStore<>("seat");
		final Set<String> labels = new HashSet<>();
	}
}