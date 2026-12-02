package com.example.seathold.auth;

import jakarta.validation.constraints.*;

public class AuthDtos {
	private AuthDtos() {}

	public record Register(@NotBlank @Email @Size(max = 254) String email,
	                       @NotBlank @Size(min = 12, max = 128) String password) {}

	public record Login(@NotBlank @Email @Size(max = 254) String email,
	                    @NotBlank @Size(max = 128) String password) {}

	public record Refresh(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{43}") String refreshToken) {}

	public record Tokens(String accessToken, String refreshToken, long expiresIn) {}
}
