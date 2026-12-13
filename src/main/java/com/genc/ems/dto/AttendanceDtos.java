package com.genc.ems.dto;

import com.genc.ems.model.Attendance;
import com.genc.ems.model.AttendanceStatus;
import com.genc.ems.model.WorkMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Data transfer records for attendance marking and self check-in/check-out.
 */
public final class AttendanceDtos {

    private AttendanceDtos() {}

    public record AttendanceMarkRequest(
        @NotNull(message = "Employee ID is required")
        Long employeeId,

        LocalDate date,

        @NotNull(message = "Attendance status is required")
        AttendanceStatus status,

        WorkMode workMode,

        LocalTime checkInTime,

        LocalTime checkOutTime,

        @Size(max = 255)
        String notes
    ) {}

    public record CheckInRequest(
        WorkMode workMode,

        @Size(max = 255)
        String notes
    ) {}

    public record AttendanceResponse(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String department,
        LocalDate date,
        AttendanceStatus status,
        WorkMode workMode,
        LocalTime checkInTime,
        LocalTime checkOutTime,
        String notes
    ) {
        public static AttendanceResponse from(Attendance a) {
            return new AttendanceResponse(
                a.getId(),
                a.getEmployee().getId(),
                a.getEmployee().getEmployeeCode(),
                a.getEmployee().getName(),
                a.getEmployee().getDepartment(),
                a.getDate(),
                a.getStatus(),
                a.getWorkMode(),
                a.getCheckInTime(),
                a.getCheckOutTime(),
                a.getNotes()
            );
        }
    }
}
