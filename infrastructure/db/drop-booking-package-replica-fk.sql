-- Run once against a booking_db created before the appointment package replica was removed.
-- Hibernate (ddl-auto=update) never drops the old foreign key, so new packages could not be booked.
DO $$
DECLARE fk record;
BEGIN
    FOR fk IN SELECT conname FROM pg_constraint
              WHERE contype = 'f' AND conrelid = 'appointment'::regclass
                AND confrelid = to_regclass('medical_package_rep')
    LOOP
        EXECUTE format('ALTER TABLE appointment DROP CONSTRAINT %I', fk.conname);
    END LOOP;
END $$;
