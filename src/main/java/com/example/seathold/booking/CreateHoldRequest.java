package com.example.seathold.booking;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateHoldRequest(@NotNull UUID eventSeatId) {
}
