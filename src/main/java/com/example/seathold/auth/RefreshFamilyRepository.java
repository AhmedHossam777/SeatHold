package com.example.seathold.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshFamilyRepository extends JpaRepository<RefreshFamily, Long> {
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT f FROM RefreshFamily f where f.id = :id")
	Optional<RefreshFamily> lockFamily(@Param("id") long id);

	@Modifying
	@Query("UPDATE RefreshFamily r SET r.revoked = TRUE where r.id=:id")
	Boolean revokeFamily(@Param("id") long id);
}