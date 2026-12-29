-- Run after Hibernate has added leads.activity_status. Back up the database first.
-- Preserve any activity statuses already assigned.
UPDATE leads SET activity_status = 'ACTIVE' WHERE activity_status IS NULL;
