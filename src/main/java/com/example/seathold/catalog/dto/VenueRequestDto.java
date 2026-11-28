package com.example.seathold.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VenueRequestDto(@NotBlank @Size(max = 120) String name) {
}