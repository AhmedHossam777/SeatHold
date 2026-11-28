package com.example.seathold.catalog.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController("/venues")
public class VenueController {
	public CatalogStore<Venue> store = new CatalogStore<>("venue");

	@PostMapping
	public Venue create(@Valid @RequestBody Input input) {
		return store.create(id -> new Venue(id, input.name().strip()));
	}

	@GetMapping
	public CatalogStore.Page<Venue> list(@RequestParam(defaultValue = "0") int page,
	                                     @RequestParam(defaultValue = "20") int size) {
		return store.page(page, size);
	}

	@GetMapping("/{id}")
	public Venue get(@PathVariable long id) {
		return store.get(id);
	}

	@PutMapping("/{id}")
	public Venue update(@PathVariable long id, @Valid @RequestBody Input input) {
		return store.replace(id, new Venue(id, input.name().strip()));
	}

	public record Input(@NotBlank @Size(max = 120) String name) {}

	public record Venue(long id, String name) {}
}
