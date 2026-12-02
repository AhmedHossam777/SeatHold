-- Enforce ownership on writes while allowing legacy rows to be assigned by an administrator.
ALTER TABLE events ADD CONSTRAINT events_owner_required CHECK (owner_id IS NOT NULL) NOT VALID;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM events WHERE owner_id IS NULL) THEN
        ALTER TABLE events VALIDATE CONSTRAINT events_owner_required;
        ALTER TABLE events ALTER COLUMN owner_id SET NOT NULL;
        ALTER TABLE events DROP CONSTRAINT events_owner_required;
    END IF;
END $$;
