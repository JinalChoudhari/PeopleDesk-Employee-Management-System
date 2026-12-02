package com.peopledesk.attendance;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;

/** One line of the monthly view: the real record, or a note explaining why there is none. */
@Getter
@AllArgsConstructor
public class DayRow {
    private final LocalDate date;
    private final Attendance record;
    private final String note;
}
