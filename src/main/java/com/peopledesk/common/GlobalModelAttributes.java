package com.peopledesk.common;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.notification.NotificationService;
import com.peopledesk.settings.SettingsService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Map;

/** Adds the values every page needs: current user, active menu item, page title, bell notifications. */
@ControllerAdvice
@RequiredArgsConstructor
public class GlobalModelAttributes {

    private static final Map<String, String> TITLES = Map.ofEntries(
            Map.entry("dashboard", "Dashboard"),
            Map.entry("employees", "Employees"),
            Map.entry("departments", "Departments"),
            Map.entry("users", "User accounts"),
            Map.entry("my-attendance", "My attendance"),
            Map.entry("attendance", "Attendance"),
            Map.entry("my-leave", "My leave"),
            Map.entry("leave-manage", "Leave requests"),
            Map.entry("leave", "Leave"),
            Map.entry("my-tasks", "My tasks"),
            Map.entry("tasks", "Tasks"),
            Map.entry("announcements", "Announcements"),
            Map.entry("notifications", "Notifications"),
            Map.entry("audit", "Activity log"),
            Map.entry("settings", "Settings"),
            Map.entry("payroll", "Payroll"),
            Map.entry("payslips", "My payslips"),
            Map.entry("reports", "Reports"),
            Map.entry("profile", "My profile"));

    private final NotificationService notifications;
    private final SettingsService settings;

    @ModelAttribute
    public void addGlobals(Authentication auth, HttpServletRequest req, Model model) {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        String nav = navKey(path);
        model.addAttribute("activeNav", nav);
        model.addAttribute("pageTitle", TITLES.getOrDefault(nav, "PeopleDesk"));

        if (auth != null && auth.getPrincipal() instanceof AppUserDetails me) {
            model.addAttribute("me", me);
            model.addAttribute("unreadCount", notifications.unreadCount(me.getId()));
            model.addAttribute("recentNotifications", notifications.recent(me.getId()));
            model.addAttribute("companyName", settings.get("company_name", "PeopleDesk"));
        }
    }

    private String navKey(String path) {
        if (path.startsWith("/attendance/me")) return "my-attendance";
        if (path.startsWith("/leave/manage")) return "leave-manage";
        if (path.startsWith("/leave")) return "my-leave";
        if (path.startsWith("/tasks/my")) return "my-tasks";
        String[] parts = path.split("/");
        return parts.length > 1 ? parts[1] : "dashboard";
    }
}
