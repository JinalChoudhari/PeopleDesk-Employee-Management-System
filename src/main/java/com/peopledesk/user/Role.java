package com.peopledesk.user;

public enum Role {
    ADMIN("Admin"), HR("HR"), EMPLOYEE("Employee");

    private final String label;

    Role(String label) { this.label = label; }

    public String getLabel() { return label; }
}
