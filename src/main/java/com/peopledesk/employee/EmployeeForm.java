package com.peopledesk.employee;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Getter
@Setter
public class EmployeeForm {

    /** Optional on create (auto-generated when blank); cannot be changed afterwards. */
    @Size(max = 20)
    private String employeeCode;

    @NotBlank(message = "Full name is required")
    @Size(max = 120)
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 150)
    private String email;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Enter 10 to 15 digits (country code optional)")
    private String mobile;

    @Size(max = 300)
    private String address;

    @NotNull(message = "Choose a department")
    private Long departmentId;

    @Size(max = 100)
    private String designation;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate joiningDate;

    private Long managerId;

    public static EmployeeForm from(Employee e) {
        EmployeeForm f = new EmployeeForm();
        f.setEmployeeCode(e.getEmployeeCode());
        f.setFullName(e.getFullName());
        f.setEmail(e.getEmail());
        f.setMobile(e.getMobile());
        f.setAddress(e.getAddress());
        f.setDepartmentId(e.getDepartment().getId());
        f.setDesignation(e.getDesignation());
        f.setJoiningDate(e.getJoiningDate());
        f.setManagerId(e.getManager() != null ? e.getManager().getId() : null);
        return f;
    }
}
