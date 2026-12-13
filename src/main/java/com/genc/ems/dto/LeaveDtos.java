package com.genc.ems.dto;

import com.genc.ems.model.LeaveRequest;
import com.genc.ems.model.LeaveStatus;
import com.genc.ems.model.LeaveType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Data transfer records for leave application and approval workflows.
 */
public final class LeaveDtos {

    private LeaveDtos() {}

    public record LeaveApplyRequest(
        Long employeeId,

        LeaveType leaveType,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        @NotBlank(message = "Please provide a reason for your leave")
        @Size(min = 3, max = 600, message = "Reason must be between 3 and 600 characters")
        String reason
    ) {}

    public record LeaveDecisionRequest(
        @NotNull(message = "Decision status is required")
        LeaveStatus status,

        @Size(max = 400)
        String reviewerComment
    ) {}

    public record LeaveResponse(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String department,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int daysCount,
        String reason,
        LeaveStatus status,
        String reviewerComment,
        String reviewedBy,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt
    ) {
        public static LeaveResponse from(LeaveRequest l) {
            return new LeaveResponse(
                l.getId(),
                l.getEmployee().getId(),
                l.getEmployee().getEmployeeCode(),
                l.getEmployee().getName(),
                l.getEmployee().getDepartment(),
                l.getLeaveType(),
                l.getStartDate(),
                l.getEndDate(),
                l.getDaysCount(),
                l.getReason(),
                l.getStatus(),
                l.getReviewerComment(),
                l.getReviewedBy(),
                l.getReviewedAt(),
                l.getCreatedAt()
            );
        }
    }
}
