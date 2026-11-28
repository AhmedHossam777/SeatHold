package com.example.seathold.catalog.venue;

public record VenueResponseDto(Long id, String name) {
	public static VenueResponseDto from(VenueRow venueRow) {
		return new VenueResponseDto(venueRow.getId(), venueRow.getName());
	}
}
