package com.peopledesk.attendance;

import com.peopledesk.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** One record per employee per day (unique constraint in the database). */
@Entity
@Table(name = "attendance")
@Getter
@Setter
public class Attendance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "check_in")
    private LocalDateTime checkIn;

    @Column(name = "check_out")
    private LocalDateTime checkOut;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private AttendanceStatus status = AttendanceStatus.PRESENT;

    @Column(nullable = false)
    private boolean late;

    @Column(name = "early_leave", nullable = false)
    private boolean earlyLeave;

    @Column(name = "correction_reason")
    private String correctionReason;

    @Column(name = "corrected_by")
    private String correctedBy;

    @Column(name = "corrected_at")
    private LocalDateTime correctedAt;

    public String getWorkedHours() {
        if (checkIn == null || checkOut == null) return "";
        Duration d = Duration.between(checkIn, checkOut);
        return d.toHours() + "h " + d.toMinutesPart() + "m";
    }
}
