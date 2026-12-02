package com.peopledesk.attendance;

public enum AttendanceStatus {
    PRESENT("Present"), ABSENT("Absent"), HALF_DAY("Half Day"), LEAVE("Leave"), HOLIDAY("Holiday");

    private final String label;

    AttendanceStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
