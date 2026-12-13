package com.genc.ems.service;

import com.genc.ems.dto.EmployeeDtos.EmployeeRequest;
import com.genc.ems.dto.EmployeeDtos.EmployeeResponse;
import com.genc.ems.model.Employee;
import com.genc.ems.model.EmployeeStatus;
import com.genc.ems.model.EmploymentType;
import com.genc.ems.repository.AttendanceRepository;
import com.genc.ems.repository.EmployeeRepository;
import com.genc.ems.repository.LeaveRequestRepository;
import com.genc.ems.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock private EmployeeRepository employees;
    @Mock private AttendanceRepository attendance;
    @Mock private LeaveRequestRepository leaves;
    @Mock private UserRepository users;

    private EmployeeService service;

    @BeforeEach
    void setUp() {
        service = new EmployeeService(employees, attendance, leaves, users);
    }

    @Test
    void createEmployeeGeneratesCodeAndSavesNormalizedEmail() {
        EmployeeRequest req = new EmployeeRequest(
            null,
            "Aanya Sharma",
            "Aanya.Sharma@Company.com",
            "Engineering",
            "Software Engineer",
            "9876543210",
            LocalDate.of(2025, 1, 15),
            EmployeeStatus.ACTIVE,
            EmploymentType.FULL_TIME,
            "Bengaluru",
            "Vikram Nair",
            new BigDecimal("1200000")
        );

        when(employees.existsByEmailIgnoreCase("aanya.sharma@company.com")).thenReturn(false);
        when(employees.count()).thenReturn(0L);
        when(employees.existsByEmployeeCodeIgnoreCase("EMP-1001")).thenReturn(false);
        when(users.findByEmailIgnoreCase("aanya.sharma@company.com")).thenReturn(Optional.empty());
        when(employees.save(any(Employee.class))).thenAnswer(inv -> {
            Employee saved = inv.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        EmployeeResponse res = service.createEmployee(req);

        assertThat(res.id()).isEqualTo(1L);
        assertThat(res.employeeCode()).isEqualTo("EMP-1001");
        assertThat(res.email()).isEqualTo("aanya.sharma@company.com");
        assertThat(res.salary()).isEqualByComparingTo("1200000");
    }

    @Test
    void createEmployeeRejectsDuplicateEmail() {
        EmployeeRequest req = new EmployeeRequest(
            null, "Test", "dup@company.com", "HR", "Specialist",
            "9876543210", LocalDate.now(), EmployeeStatus.ACTIVE,
            EmploymentType.FULL_TIME, null, null, null
        );
        when(employees.existsByEmailIgnoreCase("dup@company.com")).thenReturn(true);

        assertThatThrownBy(() -> service.createEmployee(req))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("already exists");
    }

    @Test
    void getEmployeeMasksSalaryForOtherNonAdminViewer() {
        Employee emp = new Employee();
        emp.setId(10L);
        emp.setEmployeeCode("EMP-1010");
        emp.setName("Rohan");
        emp.setEmail("rohan@company.com");
        emp.setDepartment("Product");
        emp.setDesignation("PM");
        emp.setPhone("9999999999");
        emp.setJoiningDate(LocalDate.now());
        emp.setSalary(new BigDecimal("1500000"));

        when(employees.findById(10L)).thenReturn(Optional.of(emp));

        EmployeeResponse masked = service.getEmployee(10L, false, 99L);
        EmployeeResponse selfView = service.getEmployee(10L, false, 10L);

        assertThat(masked.salary()).isNull();
        assertThat(selfView.salary()).isEqualByComparingTo("1500000");
    }

    @Test
    void deleteEmployeeThrowsWhenMissing() {
        when(employees.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteEmployee(404L))
            .isInstanceOf(NoSuchElementException.class);
    }
}
