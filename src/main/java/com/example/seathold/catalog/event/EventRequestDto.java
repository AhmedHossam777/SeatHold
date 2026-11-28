package com.example.seathold.catalog.event;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public record EventRequestDto(@Size(max = 120) @NotBlank String title, @NotNull @JsonProperty("startsAt") Instant startAt,
                              @NotNull @Positive Long venueId) {
}