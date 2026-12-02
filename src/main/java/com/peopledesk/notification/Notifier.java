package com.peopledesk.notification;

import com.peopledesk.config.AppProperties;
import com.peopledesk.employee.Employee;
import com.peopledesk.leave.LeaveRequest;
import com.peopledesk.leave.LeaveStatus;
import com.peopledesk.payroll.Payroll;
import com.peopledesk.task.Task;
import com.peopledesk.task.TaskStatus;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

/** One place that knows which event creates which in-app notification, email and SMS. */
@Component
@RequiredArgsConstructor
public class Notifier {

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final NotificationService notifications;
    private final DeliveryService delivery;
    private final UserRepository users;
    private final AppProperties props;

    // ---------------------------------------------------------------- leave

    public void leaveSubmitted(LeaveRequest r) {
        AppUser requester = users.findByEmployeeId(r.getEmployee().getId()).orElse(null);
        Set<Role> approvers = (requester != null && requester.getRole() != Role.EMPLOYEE) ? Set.of(Role.ADMIN) : Set.of(Role.ADMIN, Role.HR);
        for (AppUser approver : users.findByRoleInAndEnabledTrue(approvers)) {
            if (requester != null && approver.getId().equals(requester.getId())) continue;
            notifications.create(approver, "New leave request",
                    r.getEmployee().getFullName() + " requested " + r.getLeaveType().getLabel() + " from "
                            + r.getStartDate().format(D) + " to " + r.getEndDate().format(D) + ".",
                    "/leave/manage?status=PENDING", "LEAVE-NEW-" + r.getId());
        }
    }

    public void leaveDecided(LeaveRequest r) {
        boolean approved = r.getStatus() == LeaveStatus.APPROVED;
        String verb = approved ? "approved" : "rejected";
        String period = r.getStartDate().format(D) + " to " + r.getEndDate().format(D);
        String comment = r.getDecisionComment() == null ? "" : " Comment: " + r.getDecisionComment();

        users.findByEmployeeId(r.getEmployee().getId()).ifPresent(u ->
                notifications.create(u, "Leave " + verb,
                        "Your " + r.getLeaveType().getLabel() + " (" + period + ") was " + verb + "." + comment,
                        "/leave", "LEAVE-DECIDED-" + r.getId()));

        String text = "Your " + r.getLeaveType().getLabel() + " from " + period + " has been " + verb + "."
                + (approved || r.getDecisionComment() == null ? "" : " Reason: " + shorten(r.getDecisionComment(), 60));
        delivery.sendSms(r.getEmployee(), approved ? "LEAVE_APPROVED" : "LEAVE_REJECTED", text,
                List.of(r.getLeaveType().getLabel(), r.getStartDate().format(D), r.getEndDate().format(D)), "sms_leave");
    }

    // ---------------------------------------------------------------- tasks

    public void taskAssigned(Task t) {
        users.findByEmployeeId(t.getAssignedTo().getId()).ifPresent(u ->
                notifications.create(u, "New task assigned",
                        "\"" + t.getTitle() + "\" is due on " + t.getDueDate().format(D) + " (" + t.getPriority().getLabel() + " priority).",
                        "/tasks/" + t.getId(), "TASK-NEW-" + t.getId()));
        delivery.sendSms(t.getAssignedTo(), "TASK_ASSIGNED",
                "New task: " + shorten(t.getTitle(), 60) + ". Due " + t.getDueDate().format(D) + ".",
                List.of(shorten(t.getTitle(), 60), t.getDueDate().format(D)), "sms_task");
    }

    /** Tells the person who assigned the task when someone else changes its status. */
    public void taskStatusChanged(Task t, AppUser actor, TaskStatus old) {
        AppUser assigner = t.getAssignedBy();
        if (assigner.getId().equals(actor.getId())) return;
        notifications.create(assigner, "Task " + t.getStatus().getLabel().toLowerCase(),
                actor.getDisplayName() + " moved \"" + t.getTitle() + "\" from " + old.getLabel() + " to " + t.getStatus().getLabel() + ".",
                "/tasks/" + t.getId(), null);
    }

    /** @return true if a new reminder was created (false if it was already sent today) */
    public boolean taskDeadline(Task t, boolean overdue) {
        AppUser user = users.findByEmployeeId(t.getAssignedTo().getId()).orElse(null);
        if (user == null) return false;
        String key = (overdue ? "OVERDUE-" : "DUE-") + t.getId() + "-" + LocalDate.now();
        String title = overdue ? "Task overdue" : "Task due soon";
        String msg = "\"" + t.getTitle() + "\" " + (overdue ? "was due on " : "is due on ") + t.getDueDate().format(D) + ".";
        boolean created = notifications.create(user, title, msg, "/tasks/" + t.getId(), key);
        if (created) {
            delivery.sendSms(t.getAssignedTo(), overdue ? "TASK_OVERDUE" : "TASK_DEADLINE",
                    "Reminder: " + shorten(t.getTitle(), 60) + (overdue ? " was due " : " is due ") + t.getDueDate().format(D) + ".",
                    List.of(shorten(t.getTitle(), 60), t.getDueDate().format(D)), "sms_task");
        }
        return created;
    }

    // ---------------------------------------------------------------- accounts

    /** Sends the set-password link by email (never a password) plus an SMS heads-up. */
    public void accountCreated(AppUser u, String rawToken) {
        String link = props.getBaseUrl() + "/reset-password?token=" + rawToken;
        delivery.sendEmail(u.getEmail(), "ACCOUNT_CREATED", "Your PeopleDesk account",
                "Hello " + u.getDisplayName() + ",\n\nAn account has been created for you on PeopleDesk.\n"
                        + "Username: " + u.getUsername() + "\n\n"
                        + "Set your password using this link (valid for " + props.getSecurity().getSetPasswordHours() + " hours, single use):\n"
                        + link + "\n\nIf you did not expect this, ignore this email.");
        notifications.create(u, "Welcome to PeopleDesk", "Your account is ready. Please keep your password private.", "/profile", null);
        delivery.sendSms(u.getEmployee(), "ACCOUNT_CREATED",
                "Your PeopleDesk account has been created. Check your email to set your password.",
                List.of(u.getDisplayName()), "sms_account");
    }

    public void passwordReset(AppUser u, String rawToken) {
        String link = props.getBaseUrl() + "/reset-password?token=" + rawToken;
        delivery.sendEmail(u.getEmail(), "PASSWORD_RESET", "Reset your PeopleDesk password",
                "Hello " + u.getDisplayName() + ",\n\nUse this link to choose a new password (valid for "
                        + props.getSecurity().getResetTokenMinutes() + " minutes, single use):\n" + link
                        + "\n\nIf you did not ask for this, you can ignore this email.");
    }

    // ---------------------------------------------------------------- payroll

    public void payslipReady(Payroll p) {
        users.findByEmployeeId(p.getEmployee().getId()).ifPresent(u ->
                notifications.create(u, "Payslip available", "Your payslip for " + p.getMonthLabel() + " is ready.",
                        "/payslips/" + p.getId(), "PAYSLIP-" + p.getId()));
    }

    // ---------------------------------------------------------------- announcements

    public void announcement(AppUser recipient, Announcement a) {
        notifications.create(recipient, "Announcement: " + a.getTitle(), shorten(a.getMessage(), 200),
                "/announcements", "ANN-" + a.getId());
    }

    public void announcementSms(Employee e, Announcement a) {
        delivery.sendSms(e, "ANNOUNCEMENT", shorten(a.getTitle() + ": " + a.getMessage(), 140),
                List.of(shorten(a.getTitle(), 60)), null);
    }

    private String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
