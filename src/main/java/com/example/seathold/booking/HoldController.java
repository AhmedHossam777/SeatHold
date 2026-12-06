package com.example.seathold.booking;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events/{eventId}/holds")
@RequiredArgsConstructor
@Validated
public class HoldController {
	private final HoldService holdService;

	@SecurityRequirement(name = "bearerAuth")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ResponseEntity<HoldResponse> create(@Valid @RequestBody HoldRequest holdRequest,
	                                    @PathVariable("eventId") @Positive long eventId) {

		return ResponseEntity.status(HttpStatus.CREATED).body(holdService.create(eventId, holdRequest));
	}
}
