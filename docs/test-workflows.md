# Test workflows

Start with `MAIL_MODE=log` so set-password links appear in the console.

## 1. Admin
1. Sign in with the Admin from your environment variables, enter the emailed code (console), and set the new password you are asked for.
2. **Settings**: save the work schedule, add a holiday, check leave entitlements.
3. **Employees > Add employee**: create two employees (e.g. an HR person and a normal employee). Verify each email and mobile with **Send code** (codes appear in the console in test mode).
4. **User accounts > Create account**: create `hr1` (role HR) for the first, `emp1` (role Employee) for the second. Copy each set-password link from the console and open it.
5. **Activity log**: confirm every step was recorded. **Delivery log**: confirm MOCK email/SMS entries.

## 2. Employee (`emp1`)
1. Sign in, set a password if asked. Dashboard shows check-in, leave balance and tasks.
2. **Check in**, then **Check out** (My attendance shows the day, late/early flags appear after the schedule was saved).
3. **My leave > Apply**: Casual leave for 2 working days. Try overlapping dates: it is blocked. Try more days than the balance: it is blocked.
4. Open **/employees** by typing the URL: access denied (403). Backend enforces roles, not just menus.

## 3. HR (`hr1`)
1. **Leave requests**: approve `emp1`'s request with a comment. Reject another and note that a comment is mandatory.
2. **Tasks > Assign task** to `emp1`. HR cannot assign to an Admin account.
3. **Attendance > Mark or correct**: change a record with a reason; check it appears as "Corrected".
4. **Announcements**: publish for one department only.
5. HR cannot open User accounts, Settings or Activity log (403).

## 4. Back as Employee
* The bell shows leave decision, task assignment and announcement. Clicking opens the related page.
* **My tasks**: set status to In Progress, add a comment, complete it. The assigner receives a notification and the task history shows each step.
* Change password, sign out, try 5 wrong passwords: the account locks for 15 minutes (Admin can unlock it under User accounts).

## 5. Payroll and payslips (Admin, then Employee)
1. **Payroll > Salaries**: set a gross salary for each employee.
2. **Payroll > Generate payroll**: choose last month, scope "One employee", deductions 2500 with a note. Net pay shows gross minus 2500.
3. Generate again for the same employee and month: refused (never overwritten). Generate for "All active employees": existing ones are left alone, employees with no salary are listed as skipped.
4. Edit a deduction in the Payroll list: net pay recalculates.
5. Sign in as the employee: bell shows "Payslip available". **My payslips** shows only their own; open it, Print, Download PDF.
6. As HR or Employee, type `/payroll` in the address bar: access denied.

## 6. Reports and exports (Admin / HR)
1. **Reports > Attendance**: set a date range and filters, check the table, then click **Excel** and **PDF**. The files match the screen.
2. **Reports > Payroll** is visible to Admin only (HR gets access denied).
3. Exports are recorded as REPORT_EXPORTED in the activity log.

## 7. Compulsory login code and contact verification
1. Sign out and in again with any account: after the password you land on the code page; the code is printed in the console (`MAIL_MODE=log`).
2. Try a wrong code (attempts count down), Resend (60 s cooldown), then the right code.
3. **Employees > Add employee**: type an email and click **Send code**, enter the code from the console, repeat for the mobile (SMS code is also in the console). Both fields show a green tick; try saving with an unverified field and it is refused.
4. **User accounts > Create account** for that employee: the set-password link appears in the console. Open it, set a password, sign in (password + code).

## 8. Automated tests
`mvn test` runs the tests in `src/test`: password rules, URL builder, payroll calculation rules, leave rules (overlap, balance),
OTP rules (expiry, attempt limit, single use, hashed storage), report exports (Excel and PDF are valid files) and role access (MockMvc).
The tests need no database.
