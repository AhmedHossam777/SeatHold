CREATE TABLE event_cache_revision
(
    event_id         bigint PRIMARY KEY REFERENCES events (id) ON DELETE CASCADE,
    summary_revision bigint NOT NULL DEFAULT 0,
    seat_revision    bigint NOT NULL DEFAULT 0
);

-- this copies the existing events into the cache revision table so that we can start tracking changes from this point forward
INSERT INTO event_cache_revision(event_id)
SELECT id
FROM events;

-- this function will be called whenever an event is inserted or updated, and will increment the summary revision if the title or start date has changed
CREATE FUNCTION track_event_summary() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF
TG_OP = 'INSERT' THEN
        INSERT INTO event_cache_revision(event_id) VALUES (NEW.id);
    ELSIF
(OLD.title, OLD.starts_at) IS DISTINCT FROM (NEW.title, NEW.starts_at) THEN
UPDATE event_cache_revision
SET summary_revision = summary_revision + 1
WHERE event_id = NEW.id;
END IF;

RETURN NULL;
END;
$$;

CREATE TRIGGER event_summary_changed
    AFTER INSERT OR
UPDATE ON events
    FOR EACH ROW EXECUTE FUNCTION track_event_summary();

-- this function will be called whenever a seat is inserted, updated, or deleted, and will increment the seat revision if the event_id, label, or hold_id has changed
CREATE FUNCTION track_event_seats() RETURNS trigger
    LANGUAGE plpgsql AS $$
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
(OLD.event_id, OLD.label, OLD.hold_id) IS DISTINCT FROM
          (NEW.event_id, NEW.label, NEW.hold_id) THEN

UPDATE event_cache_revision
SET seat_revision = seat_revision + 1
WHERE event_id IN (OLD.event_id, NEW.event_id);
END IF;

RETURN NULL;
END;
$$;

CREATE TRIGGER event_seats_changed
    AFTER INSERT OR
UPDATE OR
DELETE
ON seats
    FOR EACH ROW EXECUTE FUNCTION track_event_seats();