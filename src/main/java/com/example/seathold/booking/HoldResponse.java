package com.example.seathold.booking;

import java.time.Instant;
import java.util.UUID;

record HoldResponse(UUID eventSeatId, Instant expiresAt) {}

