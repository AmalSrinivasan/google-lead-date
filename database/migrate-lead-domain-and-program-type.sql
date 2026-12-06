-- Select the application's MySQL database before running this script.
-- Stop application writes while archiving and replacing the legacy columns.

DROP PROCEDURE IF EXISTS migrate_lead_domain_and_program_type;
DELIMITER $$
CREATE PROCEDURE migrate_lead_domain_and_program_type()
BEGIN
    DECLARE legacy_columns INT;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SELECT COUNT(*) INTO legacy_columns
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'leads'
      AND COLUMN_NAME IN ('course', 'primary_course', 'secondary_course');

    IF legacy_columns NOT IN (0, 3) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unexpected legacy lead columns. Review the schema before migrating.';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'leads' AND COLUMN_NAME = 'domain'
    ) THEN
        ALTER TABLE leads ADD COLUMN domain VARCHAR(255);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'leads' AND COLUMN_NAME = 'program_type'
    ) THEN
        ALTER TABLE leads ADD COLUMN program_type VARCHAR(255);
    END IF;

    IF legacy_columns = 3 THEN
        CREATE TABLE IF NOT EXISTS lead_course_archive (
            lead_id BIGINT PRIMARY KEY,
            course VARCHAR(255),
            primary_course VARCHAR(255),
            secondary_course VARCHAR(255)
        ) ENGINE=InnoDB;

        START TRANSACTION;
        INSERT INTO lead_course_archive (lead_id, course, primary_course, secondary_course)
        SELECT l.id, l.course, l.primary_course, l.secondary_course
        FROM leads l
        WHERE NOT EXISTS (SELECT 1 FROM lead_course_archive a WHERE a.lead_id = l.id);

        UPDATE leads
        SET domain = COALESCE(NULLIF(TRIM(primary_course), ''),
                             NULLIF(TRIM(course), ''),
                             NULLIF(TRIM(secondary_course), ''))
        WHERE domain IS NULL OR TRIM(domain) = '';
        COMMIT;

        ALTER TABLE leads DROP COLUMN course, DROP COLUMN primary_course, DROP COLUMN secondary_course;
    END IF;
END$$
DELIMITER ;
CALL migrate_lead_domain_and_program_type();
DROP PROCEDURE migrate_lead_domain_and_program_type;
