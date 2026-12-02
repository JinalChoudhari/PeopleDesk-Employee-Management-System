package com.peopledesk.leave;

public enum LeaveType {
    CASUAL("Casual Leave"), SICK("Sick Leave"), EARNED("Earned Leave"), UNPAID("Unpaid Leave");

    private final String label;

    LeaveType(String label) { this.label = label; }

    public String getLabel() { return label; }
}
