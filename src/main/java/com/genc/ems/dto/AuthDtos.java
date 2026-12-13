package com.genc.ems.dto;

import jakarta.validation.constraints.*;

/**
 * Data transfer records for authentication, onboarding, and account management.
 */
public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Name must be between 2 and 120 characters")
        String name,

        @Email(message = "Enter a valid work email")
        @NotBlank(message = "Work email is required")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be at least 8 characters")
        String password,

        @NotBlank(message = "Department is required")
        @Size(max = 80)
        String department,

        @NotBlank(message = "Designation is required")
        @Size(max = 100)
        String designation,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+\\-\\s()]{7,20}$", message = "Enter a valid phone number")
        String phone,

        @Size(max = 100)
        String location
    ) {}

    public record BootstrapAdminRequest(
        @Email(message = "Enter a valid admin email")
        @NotBlank(message = "Admin email is required")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be at least 8 characters")
        String password,

        @Size(max = 120)
        String name
    ) {}

    public record ChangePasswordRequest(
        @NotBlank(message = "Current password is required")
        String currentPassword,

        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 72, message = "New password must be at least 8 characters")
        String newPassword
    ) {}

    public record AuthMeResponse(
        Long userId,
        String email,
        String role,
        Long employeeId,
        String employeeCode,
        String name,
        String department,
        String designation,
        Integer annualLeaveBalance,
        Integer sickLeaveBalance,
        Integer casualLeaveBalance
    ) {}

    public record AuthStatusResponse(
        boolean needsBootstrap,
        long totalUsers
    ) {}
}
