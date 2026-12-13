package com.genc.ems.controller;

import com.genc.ems.dto.EmployeeDtos.*;
import com.genc.ems.model.EmployeeStatus;
import com.genc.ems.model.EmploymentType;
import com.genc.ems.model.Role;
import com.genc.ems.model.User;
import com.genc.ems.service.AuthService;
import com.genc.ems.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for employee directory CRUD, multi-criteria filtering, CSV export, and self-service profile updates.
 */
@RestController
@RequestMapping("/api")
public class EmployeeController {

    private final EmployeeService employeeService;
    private final AuthService authService;

    public EmployeeController(EmployeeService employeeService, AuthService authService) {
        this.employeeService = employeeService;
        this.authService = authService;
    }

    @GetMapping("/employees")
    public List<EmployeeResponse> list(
        @RequestParam(defaultValue = "") String q,
        @RequestParam(defaultValue = "") String department,
        @RequestParam(required = false) EmployeeStatus status,
        @RequestParam(required = false) EmploymentType employmentType,
        @RequestParam(defaultValue = "id") String sortBy,
        @RequestParam(defaultValue = "desc") String sortDir,
        Authentication auth
    ) {
        User viewer = authService.findUserByEmail(auth.getName());
        boolean isAdmin = viewer.getRole() == Role.ADMIN;
        Long viewerEmpId = viewer.getEmployee() != null ? viewer.getEmployee().getId() : null;
        return employeeService.listEmployees(q, department, status, employmentType, sortBy, sortDir, isAdmin, viewerEmpId);
    }

    @GetMapping("/employees/departments")
    public List<String> departments() {
        return employeeService.listDepartments();
    }

    @GetMapping("/employees/{id}")
    public EmployeeResponse getOne(@PathVariable Long id, Authentication auth) {
        User viewer = authService.findUserByEmail(auth.getName());
        boolean isAdmin = viewer.getRole() == Role.ADMIN;
        Long viewerEmpId = viewer.getEmployee() != null ? viewer.getEmployee().getId() : null;
        return employeeService.getEmployee(id, isAdmin, viewerEmpId);
    }

    @PostMapping("/employees")
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.createEmployee(req));
    }

    @PutMapping("/employees/{id}")
    public EmployeeResponse update(@PathVariable Long id, @Valid @RequestBody EmployeeRequest req) {
        return employeeService.updateEmployee(id, req);
    }

    @DeleteMapping("/employees/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
        return Map.of("message", "Employee record deleted successfully.");
    }

    @PutMapping("/profile")
    public EmployeeResponse updateOwnProfile(
        @Valid @RequestBody ProfileUpdateRequest req,
        Authentication auth
    ) {
        User user = authService.findUserByEmail(auth.getName());
        if (user.getEmployee() == null) {
            throw new IllegalArgumentException("Your user account is not linked to an employee profile.");
        }
        return employeeService.updateOwnProfile(user.getEmployee().getId(), req);
    }

    @GetMapping("/employees/export")
    public ResponseEntity<String> exportCsv(Authentication auth) {
        User viewer = authService.findUserByEmail(auth.getName());
        boolean isAdmin = viewer.getRole() == Role.ADMIN;
        Long viewerEmpId = viewer.getEmployee() != null ? viewer.getEmployee().getId() : null;
        List<EmployeeResponse> list = employeeService.listEmployees("", "", null, null, "id", "asc", isAdmin, viewerEmpId);

        StringBuilder sb = new StringBuilder("Employee Code,Name,Email,Department,Designation,Location,Employment Type,Status,Joining Date,Phone\n");
        for (EmployeeResponse e : list) {
            sb.append(csv(e.employeeCode())).append(',')
              .append(csv(e.name())).append(',')
              .append(csv(e.email())).append(',')
              .append(csv(e.department())).append(',')
              .append(csv(e.designation())).append(',')
              .append(csv(e.location())).append(',')
              .append(csv(e.employmentType() != null ? e.employmentType().name() : "")).append(',')
              .append(csv(e.status() != null ? e.status().name() : "")).append(',')
              .append(csv(e.joiningDate() != null ? e.joiningDate().toString() : "")).append(',')
              .append(csv(e.phone())).append('\n');
        }

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"employees.csv\"")
            .contentType(MediaType.parseMediaType("text/csv"))
            .body(sb.toString());
    }

    private String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
