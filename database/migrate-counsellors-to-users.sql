-- MySQL migration. Stop the application and back up the database first.
-- Run once against the existing schema BEFORE starting the updated application.
-- Every counsellor must have a linked COUNSELLOR user in the old application.
-- MySQL DDL commits implicitly. Restore the backup if execution is interrupted.
DELIMITER $$
CREATE PROCEDURE migrate_counsellors_to_users()
BEGIN
    DECLARE finished INT DEFAULT 0;
    DECLARE child_table VARCHAR(64);
    DECLARE constraint_name VARCHAR(64);
    DECLARE old_fks CURSOR FOR
        SELECT TABLE_NAME, CONSTRAINT_NAME
        FROM information_schema.KEY_COLUMN_USAGE
        WHERE TABLE_SCHEMA = DATABASE()
          AND REFERENCED_TABLE_NAME = 'counsellors';
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished = 1;

    IF EXISTS (
        SELECT 1 FROM counsellors c
        LEFT JOIN users u ON u.counsellor_id = c.id AND u.role = 'COUNSELLOR'
        WHERE u.id IS NULL
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Link every counsellor to a COUNSELLOR user using the old application before migration';
    END IF;
    IF EXISTS (
        SELECT 1 FROM users WHERE counsellor_id IS NOT NULL AND role <> 'COUNSELLOR'
    ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'A non-counsellor user has a counsellor link; resolve before migration';
    END IF;

    ALTER TABLE users ADD COLUMN auto_assignment_enabled BOOLEAN NOT NULL DEFAULT TRUE,
                      ADD COLUMN last_assigned_at DATETIME(6) NULL;

    OPEN old_fks;
    fk_loop: LOOP
        FETCH old_fks INTO child_table, constraint_name;
        IF finished = 1 THEN LEAVE fk_loop; END IF;
        SET @drop_fk = CONCAT('ALTER TABLE `', REPLACE(child_table, '`', '``'),
            '` DROP FOREIGN KEY `', REPLACE(constraint_name, '`', '``'), '`');
        PREPARE statement FROM @drop_fk;
        EXECUTE statement;
        DEALLOCATE PREPARE statement;
    END LOOP;
    CLOSE old_fks;

    START TRANSACTION;
    UPDATE users u JOIN counsellors c ON c.id = u.counsellor_id
       SET u.auto_assignment_enabled = c.auto_assignment_enabled,
           u.last_assigned_at = c.last_assigned_at,
           u.active = (u.active AND c.active),
           u.token_version = u.token_version + 1;
    UPDATE leads l JOIN users u ON u.counsellor_id = l.assigned_to
       SET l.assigned_to = u.id;
    UPDATE lead_follow_up f JOIN users u ON u.counsellor_id = f.assigned_to
       SET f.assigned_to = u.id;
    UPDATE lead_follow_up f JOIN users u ON u.counsellor_id = f.completed_by
       SET f.completed_by = u.id;
    COMMIT;

    ALTER TABLE leads ADD CONSTRAINT fk_lead_user FOREIGN KEY (assigned_to) REFERENCES users(id);
    ALTER TABLE lead_follow_up
        ADD CONSTRAINT fk_followup_assigned_user FOREIGN KEY (assigned_to) REFERENCES users(id),
        ADD CONSTRAINT fk_followup_completed_user FOREIGN KEY (completed_by) REFERENCES users(id);

    -- Preserve the mapping and original profiles for migration verification.
    CREATE TABLE counsellor_user_migration_map AS
        SELECT counsellor_id, id AS user_id FROM users WHERE counsellor_id IS NOT NULL;
    ALTER TABLE users DROP COLUMN counsellor_id;
    RENAME TABLE counsellors TO counsellors_archive;
END$$
DELIMITER ;
CALL migrate_counsellors_to_users();
DROP PROCEDURE migrate_counsellors_to_users;
