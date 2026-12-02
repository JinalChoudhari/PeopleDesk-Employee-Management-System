package com.peopledesk.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PageUrlTest {

    @Test
    void skipsBlankValuesAndEncodes() {
        assertEquals("/employees?q=a+b&status=ACTIVE&",
                PageUrl.build("/employees", "q", "a b", "dept", null, "designation", " ", "status", "ACTIVE"));
    }
}
