package com.example.seathold.catalog.seat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SeatRequestDto(@NotBlank @Size(max = 30) String label) {}
