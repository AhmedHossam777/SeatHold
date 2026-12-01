package com.example.seathold.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshCredentialRepository extends JpaRepository<RefreshCredential, String> {
	@Query("SELECT c.familyId FROM RefreshCredential c where c.digest = :digest")
	Optional<Long> familyFor(@Param("digest") String digest);
}