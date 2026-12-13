package com.genc.ems.service;

import com.genc.ems.dto.EmployeeDtos.EmployeeRequest;
import com.genc.ems.dto.EmployeeDtos.EmployeeResponse;
import com.genc.ems.dto.EmployeeDtos.ProfileUpdateRequest;
import com.genc.ems.model.*;
import com.genc.ems.repository.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Business logic for managing employee directory records, search/filtering, and profiles.
 */
@Service
public class EmployeeService {

    private final EmployeeRepository employees;
    private final AttendanceRepository attendance;
    private final LeaveRequestRepository leaves;
    private final UserRepository users;

    public EmployeeService(
        EmployeeRepository employees,
        AttendanceRepository attendance,
        LeaveRequestRepository leaves,
        UserRepository users
    ) {
        this.employees = employees;
        this.attendance = attendance;
        this.leaves = leaves;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> listEmployees(
        String query,
        String department,
        EmployeeStatus status,
        EmploymentType employmentType,
        String sortBy,
        String sortDir,
        boolean includeSalary,
        Long viewerEmployeeId
    ) {
        String safeField = switch (sortBy == null ? "id" : sortBy) {
            case "name", "department", "joiningDate", "status", "employeeCode" -> sortBy;
            default -> "id";
        };
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        List<Employee> results = employees.searchAndFilter(
            query == null ? "" : query.trim(),
            department == null ? "" : department.trim(),
            status,
            employmentType,
            Sort.by(dir, safeField)
        );
        return results.stream()
            .map(e -> EmployeeResponse.from(e, includeSalary || e.getId().equals(viewerEmployeeId)))
            .toList();
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployee(Long id, boolean includeSalary, Long viewerEmployeeId) {
        Employee employee = findEntity(id);
        return EmployeeResponse.from(employee, includeSalary || employee.getId().equals(viewerEmployeeId));
    }

    @Transactional(readOnly = true)
    public List<String> listDepartments() {
        return employees.findDistinctDepartments();
    }

    @Transactional
    public EmployeeResponse createEmployee(EmployeeRequest req) {
        String email = req.email().trim().toLowerCase();
        if (employees.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An employee with this email already exists.");
        }
        Employee employee = new Employee();
        applyRequest(employee, req, email);
        if (req.employeeCode() != null && !req.employeeCode().isBlank()) {
            String code = req.employeeCode().trim().toUpperCase();
            if (employees.existsByEmployeeCodeIgnoreCase(code)) {
                throw new IllegalArgumentException("Employee code already exists: " + code);
            }
            employee.setEmployeeCode(code);
        } else {
            employee.setEmployeeCode(generateNextEmployeeCode());
        }
        Employee saved = employees.save(employee);

        // Link an existing user account if email matches and isn't linked yet
        users.findByEmailIgnoreCase(email).ifPresent(user -> {
            if (user.getEmployee() == null) {
                user.setEmployee(saved);
                users.save(user);
            }
        });

        return EmployeeResponse.from(saved, true);
    }

    @Transactional
    public EmployeeResponse updateEmployee(Long id, EmployeeRequest req) {
        Employee employee = findEntity(id);
        String email = req.email().trim().toLowerCase();
        if (employees.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new IllegalArgumentException("Another employee already uses this email.");
        }
        applyRequest(employee, req, email);
        if (req.employeeCode() != null && !req.employeeCode().isBlank()) {
            employee.setEmployeeCode(req.employeeCode().trim().toUpperCase());
        }
        return EmployeeResponse.from(employees.save(employee), true);
    }

    @Transactional
    public EmployeeResponse updateOwnProfile(Long employeeId, ProfileUpdateRequest req) {
        Employee employee = findEntity(employeeId);
        employee.setName(req.name().trim());
        employee.setPhone(req.phone().trim());
        if (req.location() != null && !req.location().isBlank()) {
            employee.setLocation(req.location().trim());
        }
        return EmployeeResponse.from(employees.save(employee), true);
    }

    @Transactional
    public void deleteEmployee(Long id) {
        Employee employee = findEntity(id);
        users.findByEmployeeId(id).ifPresent(user -> {
            user.setEmployee(null);
            user.setActive(false);
            users.save(user);
        });
        attendance.deleteByEmployeeId(id);
        leaves.deleteByEmployeeId(id);
        employees.delete(employee);
    }

    public Employee findEntity(Long id) {
        return employees.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Employee not found with id " + id));
    }

    public String generateNextEmployeeCode() {
        long next = employees.count() + 1001;
        String candidate = "EMP-" + next;
        while (employees.existsByEmployeeCodeIgnoreCase(candidate)) {
            next++;
            candidate = "EMP-" + next;
        }
        return candidate;
    }

    private void applyRequest(Employee e, EmployeeRequest r, String normalizedEmail) {
        e.setName(r.name().trim());
        e.setEmail(normalizedEmail);
        e.setDepartment(r.department().trim());
        e.setDesignation(r.designation().trim());
        e.setPhone(r.phone().trim());
        e.setJoiningDate(r.joiningDate());
        e.setStatus(r.status() != null ? r.status() : EmployeeStatus.ACTIVE);
        e.setEmploymentType(r.employmentType() != null ? r.employmentType() : EmploymentType.FULL_TIME);
        e.setLocation(r.location() != null && !r.location().isBlank() ? r.location().trim() : "Headquarters");
        e.setManagerName(r.managerName() != null && !r.managerName().isBlank() ? r.managerName().trim() : null);
        e.setSalary(r.salary());
    }
}
