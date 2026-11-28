package com.example.seathold.catalog.dto;

import com.example.seathold.catalog.entity.VenueRow;

public record VenueResponseDto(Long id, String name) {
	public static VenueResponseDto from(VenueRow venueRow) {
		return new VenueResponseDto(venueRow.getId(), venueRow.getName());
	}
}
