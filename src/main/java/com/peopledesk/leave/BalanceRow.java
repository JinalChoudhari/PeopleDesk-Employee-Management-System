package com.peopledesk.leave;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BalanceRow {
    private final LeaveType type;
    private final int annual;
    private final long approved;
    private final long pending;
    private final long remaining;
    private final boolean unlimited;
}
