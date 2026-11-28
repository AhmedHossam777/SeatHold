package com.example.seathold.catalog.dto;

import com.example.seathold.catalog.entity.SeatRow;

public record SeatResponseDto(Long id, String label, Long eventId) {
	public static SeatResponseDto from(SeatRow seatRow) {
		return new SeatResponseDto(seatRow.getId(), seatRow.getLabel(), seatRow.getEvent().getId());
	}
}
