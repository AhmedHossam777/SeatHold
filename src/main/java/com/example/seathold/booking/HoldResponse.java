package com.example.seathold.booking;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record HoldResponse(UUID holdId, List<Long> seatIds, Instant expiresAt) {}