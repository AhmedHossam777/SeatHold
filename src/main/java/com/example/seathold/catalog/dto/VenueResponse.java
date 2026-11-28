package com.example.seathold.catalog.dto;

import com.example.seathold.catalog.entity.VenueRow;

public record VenueResponse(Long id, String name) {
	public static VenueResponse from(VenueRow venueRow) {
		return new VenueResponse(venueRow.getId(), venueRow.getName());
	}
}
