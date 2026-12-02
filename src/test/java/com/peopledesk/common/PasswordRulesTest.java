package com.peopledesk.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordRulesTest {

    @Test
    void acceptsLettersAndNumbers() {
        assertDoesNotThrow(() -> PasswordRules.validate("Welcome123"));
    }

    @Test
    void rejectsShortOrSimplePasswords() {
        assertThrows(BusinessException.class, () -> PasswordRules.validate("Ab1"));
        assertThrows(BusinessException.class, () -> PasswordRules.validate("onlyletters"));
        assertThrows(BusinessException.class, () -> PasswordRules.validate("12345678"));
        assertThrows(BusinessException.class, () -> PasswordRules.validate(null));
    }
}
