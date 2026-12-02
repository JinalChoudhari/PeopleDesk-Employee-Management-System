package com.peopledesk.settings;

import com.peopledesk.leave.LeaveType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "leave_policies")
@Getter
@Setter
public class LeavePolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "leave_type", nullable = false, unique = true)
    private LeaveType leaveType;

    @Column(name = "annual_days", nullable = false)
    private int annualDays;
}
