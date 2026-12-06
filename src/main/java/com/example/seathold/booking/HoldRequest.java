package com.example.seathold.booking;

import jakarta.validation.constraints.*;

import java.util.List;

// hold request take a list of seatIds, take a look at seat repo for better understanding, but you add the list of
// seats you want to book
public record HoldRequest(@NotEmpty @Size(max = 10) List<@NotNull @Positive Long> seatIds) {}
