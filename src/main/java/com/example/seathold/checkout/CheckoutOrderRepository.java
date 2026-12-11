package com.example.seathold.checkout;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CheckoutOrderRepository extends JpaRepository<CheckoutOrder, UUID> {

	// FOR UPDATE locks the matching seat rows until the transaction commits or rolls back
	@Query(value = """
					SELECT checkout_state FROM seats
					WHERE hold_id = :holdId ORDER BY id FOR UPDATE
					""", nativeQuery = true)
	List<String> lockHeldSeatStates(@Param("holdId") UUID holdId);

	// FOR NO KEY UPDATE: is weaker than FOR UPDATE, as Another transaction can check a foreign key referencing the row
	@Query(value = """
					SELECT id FROM seat_hold
					WHERE id = :holdId AND customer_id = :customerId
					FOR NO KEY UPDATE
					""", nativeQuery = true)
	Optional<UUID> lockOwnedHold(@Param("holdId") UUID holdId,
	                             @Param("customerId") long customerId);

	@Query(value = """
					SELECT expires_at > clock_timestamp()
					FROM seat_hold WHERE id = :holdId
					""", nativeQuery = true)
	boolean isHoldActive(@Param("holdId") UUID holdId);

	@Modifying
	@Query(value = """
					INSERT INTO checkout_order(id, hold_id, customer_id, client_key, state,
					                           seats_count, amount_cents)
					VALUES (:id, :holdId, :customerId, :key, :state, :seatCount, :amountCents)
					ON CONFLICT DO NOTHING
					""", nativeQuery = true)
	int insertIfAbsent(@Param("id") UUID id, @Param("holdId") UUID holdId,
	                   @Param("customerId") long customerId, @Param("key") UUID key,
	                   @Param("state") String state, @Param("seatCount") int seatCount,
	                   @Param("amountCents") int amountCents);

	@Modifying
	@Query(value = """
					UPDATE seats SET checkout_state = 'CHECKOUT', version = version + 1
					WHERE hold_id = :holdId AND checkout_state = 'OPEN'
					""", nativeQuery = true)
	int pinSeats(@Param("holdId") UUID holdId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from CheckoutOrder o where o.id = :orderId")
	Optional<CheckoutOrder> lockOrder(@Param("orderId") UUID orderId);

	@Modifying
	@Query(value = """
					UPDATE seats
					SET checkout_state = CASE WHEN :paid THEN 'SOLD' ELSE 'OPEN' END,
					    hold_id = CASE WHEN :paid THEN hold_id ELSE NULL END,
					    version = version + 1
					WHERE hold_id = :holdId AND checkout_state = 'CHECKOUT'
					""", nativeQuery = true)
	int resolveSeats(@Param("holdId") UUID holdId, @Param("paid") boolean paid);

	Optional<CheckoutOrder> findByCustomerIdAndClientKey(long customerId, UUID clientKey);
}