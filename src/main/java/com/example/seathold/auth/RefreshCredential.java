package com.example.seathold.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "refresh_credential")
public class RefreshCredential {
	@Id
	String digest;
	@Column(name = "family_id")
	Long familyId;
	
	boolean consumed;
}