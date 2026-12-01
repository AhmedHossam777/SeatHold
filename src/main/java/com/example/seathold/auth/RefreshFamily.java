package com.example.seathold.auth;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "refresh_family")
public class RefreshFamily {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;
	@Column(name = "account_id")
	Long accountId;
	@Column(name = "expires_at")
	Instant expiresAt;

	boolean revoked;
}