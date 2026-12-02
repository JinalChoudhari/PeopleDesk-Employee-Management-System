package com.peopledesk.attendance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class AttendanceCorrectionForm {

    @NotNull(message = "Choose an employee")
    private Long employeeId;

    @NotNull(message = "Choose a date")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate workDate;

    @NotNull(message = "Choose a status")
    private AttendanceStatus status;

    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime checkInTime;

    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime checkOutTime;

    @NotBlank(message = "A reason is required")
    @Size(max = 300)
    private String reason;
}
