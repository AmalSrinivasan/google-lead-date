# Counsellor accounts in users

## Lead domain and program type

Lead requests and responses use `domain` and `programType`. Send those keys
from the Google Sheets webhook as well. For an existing database, back it up,
stop application writes, select the database in MySQL Workbench, and run
`migrate-lead-domain-and-program-type.sql` before deploying the updated app.
The script archives the old three course fields, fills an empty domain from
primary course, course, or secondary course in that order, and removes the
legacy columns. Existing program types are preserved, and older leads without
a known program type have a null value. Hibernate creates the new fields on a
fresh database.

## Automatic Gmail follow-ups

Start the updated application to create the template table and email tracking
columns. For databases with existing Gmail history, pause email sending and run
`backfill-manual-email-counts.sql` after the schema update.

Use an access token with `PUT /api/email-templates/1` through
`PUT /api/email-templates/7` to create or replace a step. Use
`GET /api/email-templates` to list the templates stored by your scope. Admins
manage the shared sequence. Counsellors manage personal templates that take
precedence for their assigned leads. An inactive personal step pauses that step
for that counsellor's leads.

Use `DELETE /api/email-templates/{step}` to remove a step from your scope.
Success returns `204 No Content`. Deleting a personal template restores the
shared template for that step if one is active. Deleting a shared template
pauses the step for leads without an active personal template. Previous sends
remain in Gmail history. Use PUT to recreate a deleted step.

To save an attachment with a template, use the same PUT URL with Postman
**Body → form-data**. Add `name`, `subject`, `body`, `active` and any
scheduling fields as Text. Add `attachment` as a File and select a PDF, JPG,
or PNG up to 10 MB. Existing requests using `image` still work.
Leave `sendAt` out to use the delay fields. Updating the template without a
file keeps its current attachment. The app attaches the saved file on
automatic sends. For manual sends, use the `attachments` file
field in `POST /api/gmail-sender/send`.

```json
{
  "name": "Initial follow-up",
  "subject": "Following up on your enquiry",
  "body": "Thank you for your interest. Please reply if you have any questions.",
  "sendAt": null,
  "delayMinDays": 0,
  "delayMaxDays": 0,
  "active": true
}
```

Create pending `EMAIL` follow-ups using `POST /api/follow-ups`. The earliest
unattempted EMAIL follow-up by ID supplies the next step for each lead. Its
`scheduledAt` takes precedence over the template's optional `sendAt`. If both
are omitted, the delay starts when the first follow-up was created or when the
previous automatic email was sent. The scheduler saves the chosen time on the
follow-up. Dates and times for automatic scheduling use Asia/Kolkata.

Set `APP_EMAIL_AUTOMATION_ENABLED=true` in the app environment when the templates
and eligible follow-ups are ready. Existing eligible pending EMAIL follow-ups
are included. Leads need email consent and an active assigned counsellor.
Closed, converted, enrolled and lost leads are skipped. An SMTP failure or
interrupted send holds that lead's automatic step for review to avoid a duplicate
submission. Manual email remains available on unused follow-ups.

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
Set `programType` when creating or updating a counsellor to specialize their
automatic assignments. Omit it on creation or send an empty string on update
to leave the counsellor without a specialization. New leads prefer matching
active counsellors with automatic assignment enabled, using the existing
rotation within that group. If there is no match, new leads use the normal
rotation. Changing an existing lead's program type moves the lead and its
pending follow-ups if an eligible match exists.
Accepted fields are name, email, phone and autoAssignmentEnabled.
Activate or deactivate accounts through `PATCH /api/admin/users/{id}/activate`
and `PATCH /api/admin/users/{id}/deactivate`. User responses include
role, active, autoAssignmentEnabled and lastAssignedAt.
The separate /api/counsellors CRUD endpoints have been removed.
