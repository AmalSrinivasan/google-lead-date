-- Run with the application stopped, in the existing application's MySQL schema.
-- Existing rows keep their follow-up and template references.
ALTER TABLE gmail_sender MODIFY COLUMN follow_up_id BIGINT NULL;

DROP PROCEDURE IF EXISTS add_assignment_email_fields;
DELIMITER $$
CREATE PROCEDURE add_assignment_email_fields()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'leads' AND COLUMN_NAME = 'assigned_at'
    ) THEN
        ALTER TABLE leads ADD COLUMN assigned_at DATETIME(6) NULL;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gmail_sender'
          AND COLUMN_NAME = 'automatic_counsellor_id'
    ) THEN
        ALTER TABLE gmail_sender ADD COLUMN automatic_counsellor_id BIGINT NULL;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gmail_sender'
          AND COLUMN_NAME = 'automatic_recipient'
    ) THEN
        ALTER TABLE gmail_sender ADD COLUMN automatic_recipient VARCHAR(255) NULL;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gmail_sender'
          AND INDEX_NAME = 'uk_gmail_template_recipient'
    ) THEN
        ALTER TABLE gmail_sender
            ADD CONSTRAINT uk_gmail_template_recipient UNIQUE (email_template_id, automatic_recipient);
    END IF;
END$$
DELIMITER ;
CALL add_assignment_email_fields();
DROP PROCEDURE add_assignment_email_fields;
