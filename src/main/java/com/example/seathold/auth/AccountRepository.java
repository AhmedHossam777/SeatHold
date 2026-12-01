package com.example.seathold.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
	Optional<Account> findByEmail(String email);

	@Modifying
	@Query(value = """
					        INSERT INTO app_account(email,password_hash,role) VALUES (:email,:hash,'CUSTOMER')
									ON CONFLICT (email) DO NOTHING 
					""", nativeQuery = true)
	int register(@Param("email") String email, @Param("hash") String hash);
}