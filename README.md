# PeopleDesk - Employee Management System (HRMS)

Java 17 · Spring Boot 3.3 · Spring Security · Spring Data JPA · MySQL 8 · Flyway · Thymeleaf · Bootstrap 5

Role-based HRMS with three roles (Admin, HR, Employee) and a separate page for every module.
**This is the complete application** (all modules from the project synopsis).

## What works now
Login (username or email, lockout after 5 failures, forced first-login password change, forgot/reset by email link) ·
role dashboards · employees (+ photo, search, filters, soft deactivate) · departments · user accounts and roles ·
attendance (server-time check-in/out, monthly view, Admin/HR corrections with reason + audit) ·
leave (apply, working-day counting, overlap and balance rules, approve/reject with comment, auto "Leave" attendance) ·
tasks (assign, filters, progress + history, daily deadline/overdue reminders) · bell notifications ·
announcements (company or department) · SMS (MSG91 or mock) · email (SMTP or console) · delivery log ·
activity log · settings (company, work schedule, holidays, leave entitlements, two-step login switch) ·
payroll (Admin: salaries, monthly generation for one employee / a department / everyone, manual deductions, net pay) ·
payslips (employees see only their own: on screen, print, PDF) · reports with filters and Excel/PDF export ·
compulsory email one-time-code second login step ·
email ownership proof by emailed code and mobile ownership proof by SMS code before an employee, profile or account is saved.

## Requirements
* JDK 17 (any 17+ works)
* Maven 3.9+ (IntelliJ bundles one)
* MySQL 8
* Internet access in the browser (Bootstrap and icons load from a CDN)

## Run it
1. **Open** this folder in IntelliJ IDEA (*File > Open > pom.xml > Open as Project*). Let Maven download dependencies.
2. **Lombok**: IntelliJ asks to enable annotation processing - click *Enable*. (Settings > Build > Compiler > Annotation Processors.)
3. **Set environment variables** in *Run > Edit Configurations > PeopleDeskApplication > Environment variables*
   (see `.env.example`). The minimum is:
   ```
   DB_USERNAME=root;DB_PASSWORD=your-mysql-password;PEOPLEDESK_ADMIN_USER=admin;PEOPLEDESK_ADMIN_EMAIL=you@example.com;PEOPLEDESK_ADMIN_PASSWORD=ChangeMe123
   ```
4. **Run** `PeopleDeskApplication`. The database `peopledesk` and all tables are created by Flyway.
5. Open <http://localhost:8080> and sign in as the Admin. You must set a new password at first login.

Command line instead: `mvn spring-boot:run` (with the variables exported), or `mvn clean package` then `java -jar target/peopledesk-1.0.0.jar`.

## How sign-in and verification work
* **Login = password + emailed code.** After the password, a 6-digit code is emailed to the account's email and must be entered. It expires in 5 minutes, works once, and allows 5 wrong tries.
* **Email and mobile must be proven before saving.** On the employee form (and My profile, and an Admin-without-employee account) press **Send code** beside the email or mobile, enter the code the owner receives, and the field shows a green tick. Saving is refused until both are verified (the server checks this again).
* **Development mode:** with `MAIL_MODE=log` and `SMS_MODE=mock` nothing is really sent: the codes are printed in the IntelliJ console. For real delivery configure SMTP and MSG91 (`docs/sms-email-setup.md`). Real SMS in India also needs a DLT-approved OTP template (`MSG91_TEMPLATE_PHONE_OTP`).
* **Creating a login for an employee:** Employees only get a profile. Go to **User accounts > Create account**, choose the employee and role: a set-password link is emailed (console in dev mode). Then they sign in with password + emailed code.

## First steps after login
1. **Settings**: save the work schedule (late/early/half-day are *not* calculated until you do), add holidays.
2. **Employees**: add employees. **User accounts**: create logins; each person gets a set-password link by email.
   With `MAIL_MODE=log` (default) the link is printed in the console.
3. Follow `docs/test-workflows.md` for a complete Admin / HR / Employee walkthrough.

## Roles in short
| | Admin | HR | Employee |
|---|---|---|---|
| Employees | create, edit, deactivate | create, edit (not Admin accounts), no deactivate | own profile only |
| User accounts, roles, settings, activity log | yes | no | no |
| Attendance | view all, correct | view all, correct | own check-in/out and history |
| Leave | decide all | decide Employee requests | apply, track, cancel pending |
| Tasks | assign, monitor | assign (not to Admins), monitor | own tasks, update progress |
| Announcements | publish | publish | read (own scope) |
| Payroll, salaries | yes | no | own payslips only |
| Reports and exports | all, including payroll | all except payroll | no |

Permissions are enforced on the server (`@PreAuthorize` + ownership checks in services), not only by hiding menu items.

## Project layout
```
src/main/java/com/peopledesk/
  config/ common/ audit/ auth/ user/ department/ employee/ settings/
  attendance/ leave/ task/ payroll/ report/ notification/ (sms, email) dashboard/
src/main/resources/ templates/ static/ application*.yml
database/migration/   SQL migrations (packaged into the jar)
database/peopledesk_full_schema.sql   same schema as one script, for manual use in MySQL Workbench
docs/                 design, SMS/email setup, test workflows, delivery map
```
Each feature package holds its own entity, repository, service, controller and form classes.

## Configuration (environment variables)
See `.env.example`. Secrets are never in source code. Key switches: `MAIL_MODE` (log|smtp), `SMS_MODE` (mock|msg91),
`SPRING_PROFILES_ACTIVE` (dev|prod; prod enables secure cookies, so use HTTPS), `APP_BASE_URL` (used in emailed links).

## Troubleshooting
* **"Schema-validation: wrong column type ..." at startup**: a Hibernate/MySQL type-name quirk. The data is not affected. Start once with `JPA_DDL_AUTO=none` and send me the message so I can adjust the mapping.
* **Cannot connect to MySQL**: check `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`; the MySQL user needs permission to create the database.
* **No Admin / cannot log in**: the first Admin is created only if the three `PEOPLEDESK_ADMIN_*` variables are set and the password has 8+ characters with a letter and a number. Check the console for the warning.
* **Cannot get the login code (email not working)**: in development the code is printed in the IntelliJ console (look for `[EMAIL - DEV MODE`). In an emergency start once with `LOGIN_OTP_REQUIRED=false`, fix the email settings, then remove it.
* **Imported `database/peopledesk_full_schema.sql` by hand and the app complains about a non-empty schema**: start once with `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` and `SPRING_FLYWAY_BASELINE_VERSION=2`.
* **Locked out after wrong passwords**: wait 15 minutes or ask an Admin to unlock under *User accounts*.
* Lombok errors like "cannot find symbol getX()": enable annotation processing (step 2).

## Known limits (by design, per the synopsis)
Absence is never marked automatically · no leave accrual/carry-forward · SMS "delivered" status is not tracked (needs provider webhooks) ·
reminders assume one running instance · OTP is by email only (SMS OTP needs a separate DLT-approved template) ·
payroll excludes PF/ESI/TDS, statutory compliance and bank transfers · report exports are capped at 5000 rows.
