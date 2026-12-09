package com.example.seathold.catalog.availability;

import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/events/{eventId}")
@Validated
public class AvailabilityController {
	private final AvailabilityService availabilityService;

	ResponseEntity<String> summary(@PathVariable("eventId") @Positive long eventId) {
		return json(availabilityService.summary(eventId));
	}

	ResponseEntity<String> seats(@PathVariable("eventId") @Positive long eventId) {
		return json(availabilityService.seats(eventId));
	}

	private ResponseEntity<String> json(String body) {
		return ResponseEntity
						.ok()
						.cacheControl(CacheControl.noCache())
						.contentType(MediaType.APPLICATION_JSON)
						.body(body);
	}
}
