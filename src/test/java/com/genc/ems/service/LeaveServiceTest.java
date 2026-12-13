package com.genc.ems.service;

import com.genc.ems.dto.LeaveDtos.LeaveApplyRequest;
import com.genc.ems.dto.LeaveDtos.LeaveDecisionRequest;
import com.genc.ems.dto.LeaveDtos.LeaveResponse;
import com.genc.ems.model.*;
import com.genc.ems.repository.EmployeeRepository;
import com.genc.ems.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock private LeaveRequestRepository leaves;
    @Mock private EmployeeRepository employees;

    private LeaveService service;
    private Employee employee;
    private User employeeUser;
    private User adminUser;

    @BeforeEach
    void setUp() {
        service = new LeaveService(leaves, employees);

        employee = new Employee();
        employee.setId(5L);
        employee.setEmployeeCode("EMP-1005");
        employee.setName("Meera Iyer");
        employee.setDepartment("Engineering");
        employee.setAnnualLeaveBalance(10);

        employeeUser = new User();
        employeeUser.setEmail("meera@company.com");
        employeeUser.setRole(Role.EMPLOYEE);
        employeeUser.setEmployee(employee);

        adminUser = new User();
        adminUser.setEmail("admin@company.com");
        adminUser.setRole(Role.ADMIN);
    }

    @Test
    void applyLeaveComputesDaysAndDefaultsToPending() {
        LeaveApplyRequest req = new LeaveApplyRequest(
            null,
            LeaveType.ANNUAL,
            LocalDate.of(2026, 5, 10),
            LocalDate.of(2026, 5, 12),
            "Family vacation"
        );
        when(leaves.save(any(LeaveRequest.class))).thenAnswer(inv -> {
            LeaveRequest saved = inv.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        LeaveResponse res = service.applyLeave(req, employeeUser);

        assertThat(res.daysCount()).isEqualTo(3);
        assertThat(res.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(res.leaveType()).isEqualTo(LeaveType.ANNUAL);
    }

    @Test
    void applyLeaveRejectsEndDateBeforeStartDate() {
        LeaveApplyRequest req = new LeaveApplyRequest(
            null,
            LeaveType.CASUAL,
            LocalDate.of(2026, 5, 15),
            LocalDate.of(2026, 5, 10),
            "Invalid range"
        );

        assertThatThrownBy(() -> service.applyLeave(req, employeeUser))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("End date cannot be before start date");
    }

    @Test
    void decideLeaveApprovedDeductsBalance() {
        LeaveRequest req = new LeaveRequest();
        req.setId(7L);
        req.setEmployee(employee);
        req.setLeaveType(LeaveType.ANNUAL);
        req.setStartDate(LocalDate.of(2026, 6, 1));
        req.setEndDate(LocalDate.of(2026, 6, 3));
        req.setDaysCount(3);
        req.setReason("Travel");
        req.setStatus(LeaveStatus.PENDING);

        when(leaves.findById(7L)).thenReturn(Optional.of(req));
        when(leaves.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse res = service.decideLeave(7L, new LeaveDecisionRequest(LeaveStatus.APPROVED, "Enjoy!"), adminUser);

        assertThat(res.status()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(res.reviewerComment()).isEqualTo("Enjoy!");
        assertThat(employee.getAnnualLeaveBalance()).isEqualTo(7);
    }
}
