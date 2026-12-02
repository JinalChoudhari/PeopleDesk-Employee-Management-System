package com.peopledesk.report;

import com.peopledesk.common.BusinessException;

public enum ReportType {
    EMPLOYEES("employees", "Employee directory", "Name, department, designation and status of employees.", false),
    HEADCOUNT("headcount", "Department headcount", "Active and inactive employees per department.", false),
    ATTENDANCE("attendance", "Attendance", "Attendance records by date range, employee, department and status.", false),
    LEAVE("leave", "Leave requests", "Pending, approved and rejected requests by date range and type.", false),
    TASKS("tasks", "Tasks", "Tasks by status, priority, assignee and overdue state.", false),
    PAYROLL("payroll", "Payroll", "Monthly totals and employee payroll history (Admin only).", true);

    private final String key;
    private final String title;
    private final String description;
    private final boolean adminOnly;

    ReportType(String key, String title, String description, boolean adminOnly) {
        this.key = key;
        this.title = title;
        this.description = description;
        this.adminOnly = adminOnly;
    }

    public String getKey() { return key; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public boolean isAdminOnly() { return adminOnly; }

    public static ReportType fromKey(String key) {
        for (ReportType t : values()) if (t.key.equals(key)) return t;
        throw new BusinessException("Unknown report.");
    }
}
