package com.peopledesk.common;

public final class PasswordRules {
    private PasswordRules() {}

    public static void validate(String password) {
        if (password == null || password.length() < 8 || password.length() > 72
                || !password.matches(".*[A-Za-z].*") || !password.matches(".*[0-9].*")) {
            throw new BusinessException("Password must be 8 to 72 characters and contain at least one letter and one number.");
        }
    }
}
