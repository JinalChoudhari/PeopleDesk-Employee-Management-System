package com.peopledesk.task;

/** "Overdue" is not stored: it is calculated from the due date (see Task.isOverdue). */
public enum TaskStatus {
    ASSIGNED("Assigned"), IN_PROGRESS("In Progress"), COMPLETED("Completed");

    private final String label;

    TaskStatus(String label) { this.label = label; }

    public String getLabel() { return label; }
}
