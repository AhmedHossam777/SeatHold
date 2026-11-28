package com.example.seathold.catalog.seat;

public record SeatResponseDto(Long id, String label, Long eventId) {
	public static SeatResponseDto from(SeatRow seatRow) {
		return new SeatResponseDto(seatRow.getId(), seatRow.getLabel(), seatRow.getEvent().getId());
	}
}
