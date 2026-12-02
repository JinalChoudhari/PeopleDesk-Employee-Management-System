# Database design (V1)

Because this is a fresh database, the schema follows the synopsis target design directly (section 16).

| Table | Purpose | Notes |
|---|---|---|
| `users` | Login identity, BCrypt hash, role, enabled flag, lockout fields, link to employee | One role per user. HR and Employee accounts must link to an employee; only Admin may exist without one. |
| `employees` | Profile: code, contact, department, designation, joining date, manager, status | Soft delete via `status = INACTIVE`; nothing is ever removed. |
| `departments` | Name and active flag | Cannot be deactivated while it has active employees. |
| `salary_configs` | Gross salary per employee | Admin-only, kept apart from the profile so HR never sees it. |
| `attendance` | One row per employee per day | Unique `(employee_id, work_date)`; server-side timestamps; correction metadata. |
| `leave_policies` | Annual days per leave type | Simple entitlement, no accrual. |
| `leave_requests` | Type, dates, working-day count, status, decision | Overlap and balance checked in the service. |
| `tasks`, `task_updates` | Tasks and their status/comment history | "Overdue" is calculated, not stored. |
| `payroll` | Monthly gross, deductions, net | Unique `(employee_id, pay_month)`. |
| `notifications` | In-app messages | Unique `(user_id, dedupe_key)` prevents duplicate event notifications. |
| `notification_logs` | Every SMS/email attempt and provider response | Never stores secrets. |
| `password_tokens` | Set/reset password links | Only a SHA-256 hash is stored; single use; expiring. |
| `otp_verifications` | Emailed one-time codes for the optional 2-step login (BCrypt-hashed, expiring, attempt-limited) | |
| `announcements` | Company or department announcements | `department_id` NULL = company-wide. |
| `contact_verifications` | Codes proving ownership of an email or mobile before it is saved (V2) | BCrypt-hashed, expiring, attempt-limited, single use. |
| `activity_logs` | Audit trail | Actor, action, record, details, time. |
| `app_settings`, `holidays` | Organisation settings and holiday calendar | `schedule_configured` gates late/early/half-day logic. |

Defaults seeded in V1 are configuration only (departments, leave entitlements, setting values). They can all be edited in the app.
