CREATE TABLE seat_holds
(
    id          BIGINT PRIMARY KEY,
    event_id    BIGINT      NOT NULL REFERENCES events (id) ON DELETE CASCADE,
    customer_id BIGINT      NOT NULL REFERENCES app_account (id) ON DELETE CASCADE,
    expires_at  timestamptz NOT NULL,
    UNIQUE (event_id, id)
);

ALTER TABLE seats
    ADD COLUMN hold_id uuid;
ALTER TABLE seats
    ADD COLUMN version bigint NOT NULL DEFAULT 0;
ALTER TABLE seats
    ADD CONSTRAINT fk_seat_hold_event
        FOREIGN KEY (event_id, hold_id) REFERENCES seat_hold (event_id, id);