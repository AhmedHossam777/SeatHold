ALTER TABLE seats
    DROP CONSTRAINT seats_event_id_fkey,
    ADD CONSTRAINT seats_event_id_fkey
        FOREIGN KEY (event_id) REFERENCES events (id) ON DELETE CASCADE;
