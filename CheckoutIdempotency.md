# What happens if a customer clicks Pay twice?

Suppose a customer clicks **Pay**, waits a second, and clicks again. Both requests may reach SeatHold. Both may even reach the payment gateway. The checkout is designed to give the customer **one order and one charge** by using an idempotency key at each of those two boundaries. The one-charge guarantee depends on the gateway recognizing duplicate keys, including when two requests arrive together. This repository contains the gateway client. The gateway's own implementation is external.

An **idempotency key** is an identifier the caller reuses to say “this is the same operation again.” Here is how the two keys relate. The letters stand for UUIDs.

```text
Customer → SeatHold         key K = this customer's checkout attempt for hold H
SeatHold → payment gateway  key O = the saved order ID for that attempt
```

## 1. The client sends the same key on both clicks

The client should generate one UUID when the customer starts paying for a hold and reuse it for a double-click or a retry after a lost response. The controller takes that UUID from the header. The request body supplies the hold ID. The service gets the customer ID from the authenticated account.

```java
@PostMapping
public ResponseEntity<CheckoutResponse> checkout(
        @RequestHeader("Idempotency-Key") UUID key, @Valid @RequestBody CheckoutRequest input) {
    var order = checkoutService.checkout(key, input);
```

Generating a fresh UUID inside every click handler would tell SeatHold that each click starts a new attempt. Reusing the key lets the second click retrieve the first order. [CheckoutController.java](src/main/java/com/example/seathold/checkout/CheckoutController.java)

## 2. SeatHold looks for the customer's existing order

At the start of the `begin()` transaction, SeatHold locks the hold belonging to the customer, then looks up the order by customer ID and client key.

```java
repository.lockOwnedHold(holdId, customerId).orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Hold does not exist"));
var replay = repository.findByCustomerIdAndClientKey(customerId, key);
if (replay.isPresent()) {
    return sameIntent(replay.get(), holdId);
}
```

The hold query uses `FOR NO KEY UPDATE`. If both clicks reach this point together for the same hold, the second waits for the first transaction to finish. After the first commits, the second can see its order. `sameIntent()` checks that the saved order has the requested hold ID. Reusing the same key for a different owned hold raises a conflict. [CheckoutTransactions.java](src/main/java/com/example/seathold/checkout/CheckoutTransactions.java) · [CheckoutOrderRepository.java](src/main/java/com/example/seathold/checkout/CheckoutOrderRepository.java)

```text
Click 1   lock H → find no order → create order O → commit
Click 2   wait for H ............................ → find order O
```

## 3. The first click creates an order and reserves its seats for payment

For a new key, `begin()` locks the held seat rows in ID order and checks expiry. An active hold needs at least one seat, and every seat must still be `OPEN`. The transaction inserts a `PENDING` order and moves those seats into `CHECKOUT`. If the number of seats updated differs from the order's seat count, the transaction rolls back. An expired hold gets an `EXPIRED` order and skips payment.

```java
UUID orderId = UUID.randomUUID();
var initialState = active ? PENDING : EXPIRED;
int inserted = repository.insertIfAbsent(orderId, holdId, customerId, key,
        initialState.name(), seatCount, seatCount * PRICE_PER_SEAT);
```

Two pieces of SQL protect different things. The order table allows only one row for a given customer and client key. The seat update records which seats are already in checkout.

```sql
-- Constraint on checkout_order
UNIQUE (customer_id, client_key)

-- pinSeats()
UPDATE seats SET checkout_state = 'CHECKOUT', version = version + 1
WHERE hold_id = :holdId AND checkout_state = 'OPEN'
```

The insert uses `ON CONFLICT DO NOTHING`. If it inserts zero rows, the code looks up the existing order and checks the hold ID. Even if the customer sends a **different key** while the first payment is pending, the second attempt on the same active hold finds seats in `CHECKOUT` and fails the availability check before charging. [CheckoutTransactions.java](src/main/java/com/example/seathold/checkout/CheckoutTransactions.java) · [V7 order schema](src/main/resources/db/migration/V7__order_checkout.sql) · [CheckoutOrderRepository.java](src/main/java/com/example/seathold/checkout/CheckoutOrderRepository.java)

## 4. A pending order can reach the gateway twice with the same order ID

Once `begin()` commits, its row locks are released. If the second click finds an order that is already `PAID`, `FAILED`, or `EXPIRED`, the service immediately returns that order. If it finds `PENDING`, it can call the gateway again.

```java
var order = transactions.begin(customerId, key, input.holdId());
if (order.getState() != CheckoutOrder.State.PENDING) {
    return CheckoutResponse.from(order);
}
var reply = payments.charge(order);
```

Here the **order ID becomes the outgoing idempotency key**. Every charge request for order O carries the same key, amount, and currency.

```java
var reply = http.post().uri("/charges")
                .header("Idempotency-Key", order.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new Charge(order.getAmountCents(), "USD"))
                .retrieve().body(Reply.class);
```

```text
Click 1 → charge request, key O ─┐
                                ├→ gateway honoring key O → one charge
Click 2 → charge request, key O ─┘
```

This matters if the gateway charges the customer but its response gets lost. SeatHold treats the outcome as unknown and returns the pending order (`202 Accepted`). Retrying with the original client key leads back to order O. A gateway that honors idempotency can return the original decision for O. If it ignores the key, both requests can charge the customer. [CheckoutService.java](src/main/java/com/example/seathold/checkout/CheckoutService.java) · [PaymentGateway.java](src/main/java/com/example/seathold/checkout/PaymentGateway.java)

## 5. SeatHold records the payment result once

When a valid gateway reply arrives, `finish()` locks the order in a new transaction. Even if two callers have received the same approval, only the first one to lock the pending order applies it.

```java
var order = repository.lockOrder(orderId).orElseThrow();
if (order.getState() != PENDING) {
    return order;
}
boolean paid = reply.approved();
if (repository.resolveSeats(order.getHoldId(), paid) != order.getSeatCount()) {
    throw new IllegalStateException("Checkout inventory does not match the order");
}
order.applyPaymentResult(paid, reply.paymentRef());
```

Approval marks the seats `SOLD` and the order `PAID` with its payment reference. A decline releases the seats, clears their hold, and marks the order `FAILED`. The seat changes and order result commit together. The next caller to acquire the order lock sees the stored result and returns it. [CheckoutTransactions.java](src/main/java/com/example/seathold/checkout/CheckoutTransactions.java) · [CheckoutOrder.java](src/main/java/com/example/seathold/checkout/CheckoutOrder.java)

For the customer, a retry can therefore return `202 PENDING` first and `200 PAID` later with the **same order ID**. Idempotency lets the customer learn what happened to the original payment even when the first click never produced a visible confirmation.
