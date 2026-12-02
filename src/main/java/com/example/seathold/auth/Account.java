package com.example.seathold.auth;

import jakarta.persistence.*;

@Entity
@Table(name = "app_account")
public class Account {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;
	@Column(unique = true, name = "email")
	String email;
	@Column(name = "password_hash")
	String passwordHash;
	@Enumerated(EnumType.STRING)
	Role role;

	public enum Role {CUSTOMER, ORGANIZER, ADMIN}
}
