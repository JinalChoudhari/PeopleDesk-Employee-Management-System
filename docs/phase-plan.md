# Delivery

Everything in the synopsis is delivered in this single package.

| Synopsis phase | Where it lives |
|---|---|
| 1 UI, layout, login | `templates/layout`, `auth/`, `config/SecurityConfig` |
| 2 Dashboards and navigation | `dashboard/`, sidebar in `layout/layout.html` |
| 3 Employees, departments, users | `employee/`, `department/`, `user/` |
| 4 Attendance and leave | `attendance/`, `leave/` |
| 5 Tasks | `task/` |
| 6 Notifications and SMS | `notification/` (+ `sms/`, `email/`) |
| 7 Payroll and payslips | `payroll/` |
| 8 Reports, exports, logs, settings | `report/`, `audit/`, `settings/` |
| 9 Validation, security, tests | `src/test`, `docs/test-workflows.md` |

Also implemented: compulsory email OTP at login, and email/SMS code verification of contact details before saving.
Deliberately deferred (need business rules or provider approvals): automatic absence marking, leave accrual and carry-forward,
SMS delivery receipts, statutory payroll deductions and bank transfers.
