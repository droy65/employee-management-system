package com.genc.ems.service;

import com.genc.ems.dto.LeaveDtos.*;
import com.genc.ems.model.*;
import com.genc.ems.repository.EmployeeRepository;
import com.genc.ems.repository.LeaveRequestRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Business logic for leave applications, balance tracking, cancellations, and admin approvals.
 */
@Service
public class LeaveService {

    private final LeaveRequestRepository leaves;
    private final EmployeeRepository employees;

    public LeaveService(LeaveRequestRepository leaves, EmployeeRepository employees) {
        this.leaves = leaves;
        this.employees = employees;
    }

    @Transactional(readOnly = true)
    public List<LeaveResponse> listLeaves(Long employeeId, LeaveStatus status, User viewer) {
        Long scopedEmployeeId = viewer.getRole() == Role.ADMIN
            ? employeeId
            : requireLinkedEmployee(viewer).getId();

        return leaves.filterLeaves(scopedEmployeeId, status).stream()
            .map(LeaveResponse::from)
            .toList();
    }

    @Transactional
    public LeaveResponse applyLeave(LeaveApplyRequest req, User actor) {
        Employee target;
        if (actor.getRole() == Role.ADMIN && req.employeeId() != null) {
            target = employees.findById(req.employeeId())
                .orElseThrow(() -> new NoSuchElementException("Employee not found"));
        } else {
            Employee own = requireLinkedEmployee(actor);
            if (req.employeeId() != null && !own.getId().equals(req.employeeId())) {
                throw new AccessDeniedException("Employees can only submit leave requests for themselves.");
            }
            target = own;
        }

        if (req.endDate().isBefore(req.startDate())) {
            throw new IllegalArgumentException("End date cannot be before start date.");
        }

        int days = (int) ChronoUnit.DAYS.between(req.startDate(), req.endDate()) + 1;
        LeaveType type = req.leaveType() != null ? req.leaveType() : LeaveType.ANNUAL;
        validateLeaveBalance(target, type, days);

        LeaveRequest leave = new LeaveRequest();
        leave.setEmployee(target);
        leave.setLeaveType(type);
        leave.setStartDate(req.startDate());
        leave.setEndDate(req.endDate());
        leave.setDaysCount(days);
        leave.setReason(req.reason().trim());
        leave.setStatus(LeaveStatus.PENDING);

        return LeaveResponse.from(leaves.save(leave));
    }

    @Transactional
    public LeaveResponse decideLeave(Long id, LeaveDecisionRequest req, User admin) {
        LeaveRequest leave = leaves.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Leave request not found"));

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException("Only pending leave requests can be decided.");
        }
        if (req.status() != LeaveStatus.APPROVED && req.status() != LeaveStatus.REJECTED) {
            throw new IllegalArgumentException("Decision must be APPROVED or REJECTED.");
        }

        if (req.status() == LeaveStatus.APPROVED) {
            deductLeaveBalance(leave.getEmployee(), leave.getLeaveType(), leave.getDaysCount());
            employees.save(leave.getEmployee());
        }

        leave.setStatus(req.status());
        leave.setReviewerComment(req.reviewerComment() != null ? req.reviewerComment().trim() : null);
        leave.setReviewedBy(admin.getEmail());
        leave.setReviewedAt(LocalDateTime.now());
        return LeaveResponse.from(leaves.save(leave));
    }

    @Transactional
    public LeaveResponse cancelLeave(Long id, User actor) {
        LeaveRequest leave = leaves.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Leave request not found"));

        if (actor.getRole() != Role.ADMIN) {
            Employee own = requireLinkedEmployee(actor);
            if (!leave.getEmployee().getId().equals(own.getId())) {
                throw new AccessDeniedException("You can only cancel your own leave requests.");
            }
        }
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new IllegalArgumentException("Only pending leave requests can be cancelled.");
        }
        leave.setStatus(LeaveStatus.CANCELLED);
        return LeaveResponse.from(leaves.save(leave));
    }

    private void validateLeaveBalance(Employee employee, LeaveType type, int days) {
        int available = switch (type) {
            case ANNUAL -> employee.getAnnualLeaveBalance();
            case SICK -> employee.getSickLeaveBalance();
            case CASUAL -> employee.getCasualLeaveBalance();
            case UNPAID -> Integer.MAX_VALUE;
        };
        if (days > available) {
            throw new IllegalArgumentException(
                "Insufficient " + type.name().toLowerCase() + " leave balance (" + available + " day(s) remaining)."
            );
        }
    }

    private void deductLeaveBalance(Employee employee, LeaveType type, int days) {
        validateLeaveBalance(employee, type, days);
        switch (type) {
            case ANNUAL -> employee.setAnnualLeaveBalance(employee.getAnnualLeaveBalance() - days);
            case SICK -> employee.setSickLeaveBalance(employee.getSickLeaveBalance() - days);
            case CASUAL -> employee.setCasualLeaveBalance(employee.getCasualLeaveBalance() - days);
            case UNPAID -> {}
        }
    }

    private Employee requireLinkedEmployee(User user) {
        if (user.getEmployee() == null) {
            throw new IllegalArgumentException("Your account is not linked to an employee profile.");
        }
        return user.getEmployee();
    }
}
