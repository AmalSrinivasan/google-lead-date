# Counsellor accounts in users

Counsellors are users with role `COUNSELLOR`. Assignment, follow-up performers,
ownership, dashboards and AI counsellor queries use their user IDs.
Account management uses `/api/admin/users`. Lead and follow-up assignment IDs
refer to `users.id`.

## New database

Start the application normally. Hibernate creates the user assignment columns
and relationships. The legacy migration script applies to an existing database.

## Existing database

1. Back up the database and stop writes to the application.
2. Ensure every counsellor has a linked `COUNSELLOR` account using the previous
   application version. The migration checks this requirement before changing tables.
3. Stop the application and run `migrate-counsellors-to-users.sql` against its
   MySQL database with a client that supports `DELIMITER`.
4. Start the updated application. Sign in again because the migration invalidates
   counsellor tokens. Refresh frontend cached IDs using the updated counsellor list.
5. Verify lead counts, assignments and historical follow-ups against the backup.

The script copies assignment settings, maps references through the old
`users.counsellor_id`, adds foreign keys to users and archives the old profiles
as `counsellors_archive`. `counsellor_user_migration_map` retains the ID mapping.
MySQL schema changes commit implicitly. If interrupted, restore the backup before
retrying. Test the migration on a database copy before applying it to live data.

## Creating accounts

### First superadmin

Copy `first-admin.properties.example` to `first-admin.properties` in the project
root. Enter your email and a new password of at least 12 characters, then start
the application from the project root. When `users` is empty, startup creates an
active `SUPER_ADMIN` with a BCrypt password hash. Sign in using the email and
password you entered, then remove `first-admin.properties`. Git ignores this file.

### Counsellor accounts

Send `POST /api/admin/users` with name, email, password, phone and role
`COUNSELLOR`. Omit `counsellorId`. Passwords require at least 12 characters.

Update profiles and assignment preferences through `PATCH /api/admin/users/{id}`.
Accepted fields are name, email, phone and autoAssignmentEnabled.
Activate or deactivate accounts through `PATCH /api/admin/users/{id}/activate`
and `PATCH /api/admin/users/{id}/deactivate`. User responses include
role, active, autoAssignmentEnabled and lastAssignedAt.
The separate /api/counsellors CRUD endpoints have been removed.
