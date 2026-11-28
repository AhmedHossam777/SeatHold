package com.example.seathold.catalog.dto;

import com.example.seathold.catalog.entity.EventRow;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record EventResponseDto(Long id, String title, @JsonProperty("startsAt") Instant startAt, Long venueId) {
	public static EventResponseDto from(EventRow eventRow) {

		return new EventResponseDto(eventRow.getId(), eventRow.getTitle(), eventRow.getStartAt(), eventRow
						.getVenue()
						.getId());
	}
}
