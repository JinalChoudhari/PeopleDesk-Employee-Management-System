package com.peopledesk.department;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class DepartmentRow {
    private final Department department;
    private final long activeEmployees;
}
