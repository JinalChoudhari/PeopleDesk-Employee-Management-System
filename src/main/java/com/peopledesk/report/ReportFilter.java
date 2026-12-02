package com.peopledesk.report;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** Every filter a report may use; each report reads only the ones that apply to it. */
@Getter
@Setter
public class ReportFilter {
    private LocalDate from;
    private LocalDate to;
    private Long employeeId;
    private Long departmentId;
    private String status;
    private String leaveType;
    private String priority;
    private boolean overdue;
    private String month;   // yyyy-MM
}
