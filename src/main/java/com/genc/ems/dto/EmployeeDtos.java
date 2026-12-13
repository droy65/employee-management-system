package com.genc.ems.dto;

import com.genc.ems.model.Employee;
import com.genc.ems.model.EmployeeStatus;
import com.genc.ems.model.EmploymentType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Data transfer records for employee directory CRUD and self-service profile updates.
 */
public final class EmployeeDtos {

    private EmployeeDtos() {}

    public record EmployeeRequest(
        @Size(max = 24)
        String employeeCode,

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Name must be between 2 and 120 characters")
        String name,

        @Email(message = "Enter a valid work email")
        @NotBlank(message = "Work email is required")
        String email,

        @NotBlank(message = "Department is required")
        @Size(max = 80)
        String department,

        @NotBlank(message = "Designation is required")
        @Size(max = 100)
        String designation,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+\\-\\s()]{7,20}$", message = "Enter a valid phone number")
        String phone,

        @NotNull(message = "Joining date is required")
        LocalDate joiningDate,

        @NotNull(message = "Status is required")
        EmployeeStatus status,

        EmploymentType employmentType,

        @Size(max = 100)
        String location,

        @Size(max = 120)
        String managerName,

        @DecimalMin(value = "0.0", inclusive = true, message = "Salary cannot be negative")
        BigDecimal salary
    ) {}

    public record ProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120)
        String name,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+\\-\\s()]{7,20}$", message = "Enter a valid phone number")
        String phone,

        @Size(max = 100)
        String location
    ) {}

    public record EmployeeResponse(
        Long id,
        String employeeCode,
        String name,
        String email,
        String department,
        String designation,
        LocalDate joiningDate,
        String phone,
        EmployeeStatus status,
        EmploymentType employmentType,
        String location,
        String managerName,
        BigDecimal salary,
        int annualLeaveBalance,
        int sickLeaveBalance,
        int casualLeaveBalance
    ) {
        public static EmployeeResponse from(Employee e, boolean includeSalary) {
            return new EmployeeResponse(
                e.getId(),
                e.getEmployeeCode(),
                e.getName(),
                e.getEmail(),
                e.getDepartment(),
                e.getDesignation(),
                e.getJoiningDate(),
                e.getPhone(),
                e.getStatus(),
                e.getEmploymentType(),
                e.getLocation(),
                e.getManagerName(),
                includeSalary ? e.getSalary() : null,
                e.getAnnualLeaveBalance(),
                e.getSickLeaveBalance(),
                e.getCasualLeaveBalance()
            );
        }
    }
}
