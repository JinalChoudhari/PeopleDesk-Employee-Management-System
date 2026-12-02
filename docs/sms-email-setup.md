# SMS and email setup

Both channels have a **test mode that is on by default**, so the app works without any provider account.

## Test mode (default)
* `MAIL_MODE=log` : emails (including set-password links) are printed in the IntelliJ console. **Development only.**
* `SMS_MODE=mock` : SMS text is printed in the console; nothing is sent.
* Every attempt is recorded under **Activity log > SMS and email delivery** with status `MOCK`.

## Live email (SMTP)
Set `MAIL_MODE=smtp`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, and `APP_BASE_URL` (the public address used in links).
Gmail needs an app password; business providers (SES, SendGrid, Zoho...) give SMTP credentials.

### Compulsory login code (OTP) by email
Every sign-in needs a 6-digit code emailed after the password (valid 5 minutes, single use, resend after 60 seconds, 5 wrong attempts maximum). It uses the same email channel, so configure SMTP before going live.
Emergency only: start with `LOGIN_OTP_REQUIRED=false` if email is broken and nobody can sign in.

### Verifying email addresses and mobile numbers
When an email or mobile is entered for an employee, profile or account, a code is sent to that email (by email) or that mobile (by SMS) and must be entered before saving. Codes: 6 digits, valid 10 minutes, 5 wrong attempts, 60 s resend cooldown, max 5 codes per address per hour.

## Live SMS (MSG91)
1. Create an MSG91 account and get the **Auth Key**.
2. India requires DLT registration: register your entity and sender ID, then get a template approved for each message you want to send. Check MSG91's current requirements and pricing before relying on it.
3. In MSG91, create one **Flow** per event using the approved template. Use `##var1##`, `##var2##` as placeholders.
4. Set the environment variables:

| Variable | Template variables (in order) |
|---|---|
| `MSG91_TEMPLATE_LEAVE_APPROVED` / `_LEAVE_REJECTED` | var1 leave type, var2 from date, var3 to date |
| `MSG91_TEMPLATE_TASK_ASSIGNED` | var1 task title, var2 due date |
| `MSG91_TEMPLATE_TASK_DEADLINE` / `_TASK_OVERDUE` | var1 task title, var2 due date |
| `MSG91_TEMPLATE_ACCOUNT_CREATED` | var1 person's name |
| `MSG91_TEMPLATE_ANNOUNCEMENT` | var1 announcement title |
| `MSG91_TEMPLATE_PHONE_OTP` | var1 the 6-digit code (template text like: `Your PeopleDesk code is ##var1##`) |

5. Set `SMS_MODE=msg91` and `MSG91_AUTH_KEY`. Restart.

Status meanings: `SUBMITTED` = MSG91 accepted the request (not proof of handset delivery), `FAILED` = error text from the provider, `MOCK` = test mode.
Mobile numbers of 10 digits get `91` added automatically.

Admin controls (Settings) let you switch SMS off per event group. Announcements send SMS only when the box is ticked on that announcement.

To use Twilio instead, add a class implementing `SmsProvider` (see `Msg91SmsProvider`) and a new `SMS_MODE` value.
No credentials are stored in source code; all come from environment variables.
