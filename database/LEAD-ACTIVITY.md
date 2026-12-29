# Lead activity

`activityStatus` is separate from `leadStage`. A completed follow-up is evaluated when saved, and a scheduler rechecks all leads approximately hourly, including existing history. The scheduler runs independently of email automation and can be configured with `app.lead-activity.poll-ms`. Time is interpreted in Asia/Kolkata and 15 days means 15 consecutive 24-hour periods since the first unanswered result.

The service examines completed follow-ups in completion-time order. Only exact values are recognized after trimming, case normalization, and replacing underscores or hyphens with spaces. It checks the follow-up outcome, stage at the time, and remarks. Set one of these fields to a recognized value:

- RNR, Cut Call, Call Cut, Not Answered, or No Answer starts or continues the unanswered period.
- Answered, Attended, Attend, Atten, Connected, or Interested ends the unanswered period and makes the lead active.
- Not Interested, NotInterested, Joined Somewhere, Join Somewhere, JoinSomewhere, or Blocked makes the lead inactive immediately.

An unrecognized or conflicting outcome stops the unanswered period without changing the current status. A terminal outcome has precedence if another field conflicts. An inactive lead stays inactive after another unanswered call. A later answered call makes it active. Fifteen days is elapsed time, not a requirement to make a call every day.

Free-text sentences are not interpreted by AI or substring matching. For example, a remark of `Not RNR, student answered` alone does not count as RNR or Answered. Use a recognized structured outcome or stage. Pending and cancelled follow-ups do not count. Existing completed history is evaluated when the scheduler runs, so it may change existing activity statuses on startup. No lead data or follow-up history is deleted.
