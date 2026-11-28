package com.example.seathold.catalog.controller;

import com.example.seathold.catalog.dto.VenueRequest;
import com.example.seathold.catalog.dto.VenueResponse;
import com.example.seathold.catalog.service.VenueService;
import com.example.seathold.common.dto.PageDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/venues")
@RequiredArgsConstructor
public class VenueController {
	private final VenueService venueService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public VenueResponse create(@Valid @RequestBody VenueRequest input) {
		return venueService.create(input);
	}

	@GetMapping
	public PageDto<VenueResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
	                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return venueService.getAll(page, size);
	}

	@GetMapping("/{id}")
	public VenueResponse get(@PathVariable long id) {
		return venueService.getOne(id);
	}

	@PutMapping("/{id}")
	public VenueResponse update(@PathVariable long id, @Valid @RequestBody VenueRequest input) {
		return venueService.update(input, id);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		venueService.delete(id);

		return ResponseEntity.noContent().build();
	}
}
