# Managed lead and follow-up choices

The backend stores choices in `lead_field_options`. The eight field names are `programType`, `domain`, `duration`, `leadSource`, `leadStage`, `learningMode`, `status`, and `leadStageAtTime`.

On application startup, the service adds the initial program types Course, Internship, and Certificate, the lead stage NEW, the follow-up statuses PENDING, COMPLETED, and CANCELLED, and the follow-up stage NEW. It also imports distinct values already saved in the lead and follow-up tables. Existing option rows are left as they are, including inactive rows. No Project choice is inserted.

All signed-in staff can call `GET /api/lead-field-options/fields` and `GET /api/lead-field-options/{field}`. The second route returns active choices in display order. Only SUPER_ADMIN can call `GET /api/lead-field-options/{field}/all`, `POST /api/lead-field-options/{field}`, and `PATCH /api/lead-field-options/{id}`. For example, `POST /api/lead-field-options/domain` with `{"value":"Java","displayOrder":10}` creates a choice. `PATCH /api/lead-field-options/5` with `{"active":false}` hides it from active lists. Send `{"active":true}` to restore it. Send `{"value":"New label"}` to rename the choice. The response wraps an option with `id`, `fieldName`, `value`, `active`, and `displayOrder` inside `data`.

Lead creation, Google Sheets imports, Excel imports, and lead updates check selected values on the server. Follow-up creation and updates check the applicable status and stage values. Unchanged historical values remain valid during edits. Deactivating or renaming a choice does not rewrite existing lead or follow-up records. Blank optional values remain optional. Core follow-up statuses cannot be deactivated because the task workflow uses them.

The user interface needs to call the active-choice endpoints to build dropdowns. This repository contains backend resources and does not add a frontend form.

SUPER_ADMIN can also send `DELETE /api/lead-field-options/{id}` to deactivate a choice. Success returns 204 with no response body. This retains the option and historic values, prevents startup seeding from restoring it, and allows it to be reactivated with PATCH. A missing ID returns 404. The protected core follow-up statuses return 400.
