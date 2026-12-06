-- Run after the app has created the new columns, with email sending paused.
UPDATE leads AS l
LEFT JOIN (
    SELECT follow_up.lead_id, COUNT(*) AS sent_count
    FROM gmail_sender AS mail
    JOIN lead_follow_up AS follow_up ON follow_up.id = mail.follow_up_id
    WHERE mail.status = 'SENT' AND mail.automatic_step IS NULL
    GROUP BY follow_up.lead_id
) AS history ON history.lead_id = l.id
SET l.manual_email_sent_count = COALESCE(history.sent_count, 0);
