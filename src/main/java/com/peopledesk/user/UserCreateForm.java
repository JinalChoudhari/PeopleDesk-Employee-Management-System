package com.peopledesk.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserCreateForm {
    /** Required for HR and Employee accounts; optional only for Admin accounts. */
    private Long employeeId;

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,40}$", message = "Use 3 to 40 letters, numbers, dots, dashes or underscores")
    private String username;

    /** Used only when no employee is selected (stand-alone Admin). */
    private String email;

    @NotNull(message = "Choose a role")
    private Role role;
}
