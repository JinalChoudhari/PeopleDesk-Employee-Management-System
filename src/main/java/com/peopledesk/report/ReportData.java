package com.peopledesk.report;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

/** A report as plain text cells: used for the on-screen table and for both exports. */
@Getter
@AllArgsConstructor
public class ReportData {
    private final String title;
    private final List<String> headers;
    private final List<List<String>> rows;
}
