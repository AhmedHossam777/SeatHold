ALTER TABLE seats
    ADD COLUMN checkout_state text NOT NULL DEFAULT 'OPEN';
ALTER TABLE seats
    ADD CONSTRAINT seats_checkout_state_check
        CHECK (checkout_state IN ('OPEN', 'CHECKOUT', 'SOLD')
            AND (checkout_state = 'OPEN' OR hold_id IS NOT NULL));
CREATE INDEX IF NOT EXISTS seats_hold_lookup ON seats(hold_id) WHERE hold_id IS NOT NULL;


CREATE TABLE checkout_order
(
    id           UUID PRIMARY KEY,
    hold_id      UUID        NOT NULL REFERENCES seat_hold (id) ON DELETE CASCADE,
    customer_id  BIGINT      NOT NULL REFERENCES app_account (id) ON DELETE CASCADE,
    client_key   UUID        NOT NULL,
    state        text        NOT NULL DEFAULT 'PENDING' CHECK ( state IN
                                                                ('PENDING',
                                                                 'FAILED',
                                                                 'EXPIRED',
                                                                 'PAID')),
    seats_count  int         NOT NULL,
    amount_cents int         NOT NULL,
    payment_ref  UUID UNIQUE,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),

    UNIQUE (customer_id, client_key),
    CHECK ( (state = 'PAID') = (payment_ref IS NOT NULL))
);

-- this prevents checkout from being deleted or updated if the seat is part of an active hold or order
CREATE FUNCTION protect_checkout_inventory() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF
OLD.checkout_state <> 'OPEN' OR EXISTS (
        SELECT 1 FROM seat_hold h WHERE h.id = OLD.hold_id
          AND h.expires_at > clock_timestamp()
    ) THEN
        RAISE EXCEPTION USING ERRCODE = '23514',
            CONSTRAINT = 'protected_inventory', MESSAGE = 'Seat belongs to an active hold or order';
END IF;
    IF
TG_OP = 'DELETE' THEN
        RETURN OLD;
END IF;
RETURN NEW;
END;
$$;

CREATE TRIGGER protect_checkout_inventory_before_change
    BEFORE DELETE OR
UPDATE OF id, event_id
ON seats
    FOR EACH ROW EXECUTE FUNCTION protect_checkout_inventory();



CREATE
OR REPLACE FUNCTION track_event_seats() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF
TG_OP = 'INSERT' THEN
UPDATE event_cache_revision
SET seat_revision = seat_revision + 1
WHERE event_id = NEW.event_id;
ELSIF
TG_OP = 'DELETE' THEN
UPDATE event_cache_revision
SET seat_revision = seat_revision + 1
WHERE event_id = OLD.event_id;
ELSIF
(OLD.event_id, OLD.label, OLD.hold_id, OLD.checkout_state) IS DISTINCT FROM
          (NEW.event_id, NEW.label, NEW.hold_id, NEW.checkout_state) THEN
UPDATE event_cache_revision
SET seat_revision = seat_revision + 1
WHERE event_id IN (OLD.event_id, NEW.event_id);
END IF;
RETURN NULL;
END;
$$;