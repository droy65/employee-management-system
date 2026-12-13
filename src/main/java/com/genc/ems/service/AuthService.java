package com.genc.ems.service;

import com.genc.ems.dto.AuthDtos.*;
import com.genc.ems.model.*;
import com.genc.ems.repository.EmployeeRepository;
import com.genc.ems.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.NoSuchElementException;

/**
 * Handles user registration, first-run admin bootstrap, password changes, and profile linkage.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final EmployeeRepository employees;
    private final EmployeeService employeeService;
    private final PasswordEncoder encoder;
    private final DemoDataService demoDataService;

    public AuthService(
        UserRepository users,
        EmployeeRepository employees,
        EmployeeService employeeService,
        PasswordEncoder encoder,
        DemoDataService demoDataService
    ) {
        this.users = users;
        this.employees = employees;
        this.employeeService = employeeService;
        this.encoder = encoder;
        this.demoDataService = demoDataService;
    }

    @Transactional(readOnly = true)
    public AuthStatusResponse getAuthStatus() {
        long count = users.count();
        return new AuthStatusResponse(count == 0, count);
    }

    @Transactional
    public User registerEmployee(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("This email is already registered.");
        }

        Employee employee = employees.findByEmailIgnoreCase(email).orElseGet(() -> {
            Employee created = new Employee();
            created.setEmployeeCode(employeeService.generateNextEmployeeCode());
            created.setName(req.name().trim());
            created.setEmail(email);
            created.setDepartment(req.department().trim());
            created.setDesignation(req.designation().trim());
            created.setPhone(req.phone().trim());
            created.setLocation(req.location() != null && !req.location().isBlank() ? req.location().trim() : "Headquarters");
            created.setJoiningDate(LocalDate.now());
            created.setStatus(EmployeeStatus.ACTIVE);
            created.setEmploymentType(EmploymentType.FULL_TIME);
            return employees.save(created);
        });

        User user = new User();
        user.setEmail(email);
        user.setPassword(encoder.encode(req.password()));
        user.setRole(Role.EMPLOYEE);
        user.setEmployee(employee);
        user.setActive(true);
        return users.save(user);
    }

    @Transactional
    public User bootstrapAdmin(BootstrapAdminRequest req) {
        if (users.count() > 0) {
            throw new IllegalStateException("Administrator setup is locked because users already exist.");
        }
        String email = req.email().trim().toLowerCase();
        String adminName = (req.name() != null && !req.name().isBlank()) ? req.name().trim() : "HR Administrator";

        Employee adminProfile = employees.findByEmailIgnoreCase(email).orElseGet(() -> {
            Employee e = new Employee();
            e.setEmployeeCode(employeeService.generateNextEmployeeCode());
            e.setName(adminName);
            e.setEmail(email);
            e.setDepartment("People Operations");
            e.setDesignation("HR Administrator");
            e.setPhone("0000000000");
            e.setLocation("Headquarters");
            e.setJoiningDate(LocalDate.now());
            e.setStatus(EmployeeStatus.ACTIVE);
            e.setEmploymentType(EmploymentType.FULL_TIME);
            return employees.save(e);
        });

        User admin = new User();
        admin.setEmail(email);
        admin.setPassword(encoder.encode(req.password()));
        admin.setRole(Role.ADMIN);
        admin.setEmployee(adminProfile);
        admin.setActive(true);
        User savedAdmin = users.save(admin);
        demoDataService.ensureSampleEmployeeUsers();
        return savedAdmin;
    }

    @Transactional(readOnly = true)
    public AuthMeResponse getCurrentUserDetails(String email) {
        User user = findUserByEmail(email);
        Employee emp = user.getEmployee();
        return new AuthMeResponse(
            user.getId(),
            user.getEmail(),
            "ROLE_" + user.getRole().name(),
            emp != null ? emp.getId() : null,
            emp != null ? emp.getEmployeeCode() : null,
            emp != null ? emp.getName() : user.getEmail(),
            emp != null ? emp.getDepartment() : null,
            emp != null ? emp.getDesignation() : null,
            emp != null ? emp.getAnnualLeaveBalance() : null,
            emp != null ? emp.getSickLeaveBalance() : null,
            emp != null ? emp.getCasualLeaveBalance() : null
        );
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest req) {
        User user = findUserByEmail(email);
        if (!encoder.matches(req.currentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        user.setPassword(encoder.encode(req.newPassword()));
        users.save(user);
    }

    public User findUserByEmail(String email) {
        return users.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new NoSuchElementException("User account not found"));
    }
}
