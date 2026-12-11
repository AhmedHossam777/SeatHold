package com.example.seathold.checkout;

import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.UUID;

public record CheckoutRequest(@NotNull @UUID java.util.UUID holdId) {
}
