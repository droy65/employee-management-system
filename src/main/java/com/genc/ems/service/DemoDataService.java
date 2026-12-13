package com.genc.ems.service;

import com.genc.ems.model.*;
import com.genc.ems.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Populates realistic demonstration workforce data automatically on startup
 * (when configured) or on explicit admin request.
 */
@Service
public class DemoDataService {

    private final EmployeeRepository employees;
    private final UserRepository users;
    private final AttendanceRepository attendance;
    private final LeaveRequestRepository leaves;
    private final AnnouncementRepository announcements;
    private final EmployeeService employeeService;
    private final PasswordEncoder encoder;

    @Value("${app.seed-demo-on-startup:false}")
    private boolean seedOnStartup;

    public DemoDataService(
        EmployeeRepository employees,
        UserRepository users,
        AttendanceRepository attendance,
        LeaveRequestRepository leaves,
        AnnouncementRepository announcements,
        EmployeeService employeeService,
        PasswordEncoder encoder
    ) {
        this.employees = employees;
        this.users = users;
        this.attendance = attendance;
        this.leaves = leaves;
        this.announcements = announcements;
        this.employeeService = employeeService;
        this.encoder = encoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedOnStartupIfEmpty() {
        if (!seedOnStartup) {
            return;
        }
        boolean hasUsers = users.count() > 0;
        String adminEmail = users.findAll().stream()
            .filter(u -> u.getRole() == Role.ADMIN)
            .map(User::getEmail)
            .findFirst()
            .orElse("hr-admin@peopledesk.io");
        seedSampleWorkforceInternal(adminEmail, hasUsers);
    }

    @Transactional
    public int seedSampleWorkforce(String adminEmail) {
        return seedSampleWorkforceInternal(adminEmail, true);
    }

    /**
     * Ensures sample employees have linked login accounts once an admin account exists.
     */
    @Transactional
    public void ensureSampleEmployeeUsers() {
        if (!seedOnStartup) {
            return;
        }
        for (Employee emp : employees.findAll()) {
            if (emp.getEmail().endsWith("@peopledesk.io") && !users.existsByEmailIgnoreCase(emp.getEmail())) {
                User u = new User();
                u.setEmail(emp.getEmail());
                u.setPassword(encoder.encode("Welcome@123"));
                u.setRole(Role.EMPLOYEE);
                u.setEmployee(emp);
                users.save(u);
            }
        }
    }

    private int seedSampleWorkforceInternal(String adminEmail, boolean createUserLogins) {
        List<EmployeeSeed> seeds = List.of(
            new EmployeeSeed("Aanya Sharma", "aanya.sharma@peopledesk.io", "Engineering", "Senior Backend Engineer", "9876543210", "Bengaluru", "Vikram Nair", new BigDecimal("1450000"), EmploymentType.FULL_TIME, EmployeeStatus.ACTIVE, 180),
            new EmployeeSeed("Rohan Kulkarni", "rohan.kulkarni@peopledesk.io", "Engineering", "Frontend Architect", "9876501122", "Pune", "Vikram Nair", new BigDecimal("1520000"), EmploymentType.FULL_TIME, EmployeeStatus.ACTIVE, 240),
            new EmployeeSeed("Meera Iyer", "meera.iyer@peopledesk.io", "Product", "Product Manager", "9820112233", "Chennai", "Ananya Rao", new BigDecimal("1600000"), EmploymentType.FULL_TIME, EmployeeStatus.ACTIVE, 320),
            new EmployeeSeed("Kabir Verma", "kabir.verma@peopledesk.io", "Design", "Principal UI/UX Designer", "9811445566", "Remote", "Meera Iyer", new BigDecimal("1280000"), EmploymentType.FULL_TIME, EmployeeStatus.ACTIVE, 95),
            new EmployeeSeed("Sneha Nair", "sneha.nair@peopledesk.io", "People Operations", "HR Business Partner", "9845098765", "Hyderabad", "HR Administrator", new BigDecimal("1050000"), EmploymentType.FULL_TIME, EmployeeStatus.ACTIVE, 400),
            new EmployeeSeed("Arjun Mehta", "arjun.mehta@peopledesk.io", "Finance", "Financial Analyst", "9822334455", "Mumbai", "HR Administrator", new BigDecimal("980000"), EmploymentType.CONTRACT, EmployeeStatus.ON_LEAVE, 60),
            new EmployeeSeed("Diya Patel", "diya.patel@peopledesk.io", "Engineering", "Software Engineer Intern", "9898776655", "Bengaluru", "Aanya Sharma", new BigDecimal("420000"), EmploymentType.INTERN, EmployeeStatus.ACTIVE, 25)
        );

        int createdCount = 0;
        LocalDate today = LocalDate.now();
        if (employees.count() < 6) {
            for (EmployeeSeed s : seeds) {
                if (employees.existsByEmailIgnoreCase(s.email())) {
                    continue;
                }
                Employee emp = new Employee();
                emp.setEmployeeCode(employeeService.generateNextEmployeeCode());
                emp.setName(s.name());
                emp.setEmail(s.email());
                emp.setDepartment(s.department());
                emp.setDesignation(s.designation());
                emp.setPhone(s.phone());
                emp.setLocation(s.location());
                emp.setManagerName(s.managerName());
                emp.setSalary(s.salary());
                emp.setEmploymentType(s.type());
                emp.setStatus(s.status());
                emp.setJoiningDate(today.minusDays(s.daysAgo()));
                Employee saved = employees.save(emp);
                createdCount++;

                if (createUserLogins && !users.existsByEmailIgnoreCase(s.email())) {
                    User u = new User();
                    u.setEmail(s.email());
                    u.setPassword(encoder.encode("Welcome@123"));
                    u.setRole(Role.EMPLOYEE);
                    u.setEmployee(saved);
                    users.save(u);
                }

                for (int d = 0; d <= 3; d++) {
                    LocalDate date = today.minusDays(d);
                    if (!attendance.existsByEmployeeIdAndDate(saved.getId(), date)) {
                        Attendance a = new Attendance();
                        a.setEmployee(saved);
                        a.setDate(date);
                        if (s.status() == EmployeeStatus.ON_LEAVE && d == 0) {
                            a.setStatus(AttendanceStatus.ABSENT);
                            a.setWorkMode(WorkMode.ONSITE);
                            a.setNotes("Approved medical/personal absence");
                        } else if ("Remote".equalsIgnoreCase(s.location())) {
                            a.setStatus(AttendanceStatus.REMOTE);
                            a.setWorkMode(WorkMode.REMOTE);
                            a.setCheckInTime(LocalTime.of(9, 15));
                            a.setCheckOutTime(d == 0 ? null : LocalTime.of(18, 10));
                        } else {
                            a.setStatus(d == 2 ? AttendanceStatus.LATE : AttendanceStatus.PRESENT);
                            a.setWorkMode(d == 1 ? WorkMode.HYBRID : WorkMode.ONSITE);
                            a.setCheckInTime(d == 2 ? LocalTime.of(9, 55) : LocalTime.of(9, 10));
                            a.setCheckOutTime(d == 0 ? null : LocalTime.of(18, 5));
                        }
                        attendance.save(a);
                    }
                }
            }
        }

        if (createUserLogins) {
            ensureSampleEmployeeUsers();
        }

        if (leaves.count() == 0) {
            employees.findByEmailIgnoreCase("aanya.sharma@peopledesk.io").ifPresent(e -> {
                LeaveRequest l = new LeaveRequest();
                l.setEmployee(e);
                l.setLeaveType(LeaveType.ANNUAL);
                l.setStartDate(today.plusDays(7));
                l.setEndDate(today.plusDays(9));
                l.setDaysCount(3);
                l.setReason("Family travel out of town");
                l.setStatus(LeaveStatus.PENDING);
                leaves.save(l);
            });
            employees.findByEmailIgnoreCase("diya.patel@peopledesk.io").ifPresent(e -> {
                LeaveRequest l = new LeaveRequest();
                l.setEmployee(e);
                l.setLeaveType(LeaveType.CASUAL);
                l.setStartDate(today.plusDays(3));
                l.setEndDate(today.plusDays(3));
                l.setDaysCount(1);
                l.setReason("University project viva examination");
                l.setStatus(LeaveStatus.PENDING);
                leaves.save(l);
            });
            employees.findByEmailIgnoreCase("meera.iyer@peopledesk.io").ifPresent(e -> {
                LeaveRequest l = new LeaveRequest();
                l.setEmployee(e);
                l.setLeaveType(LeaveType.SICK);
                l.setStartDate(today.minusDays(5));
                l.setEndDate(today.minusDays(4));
                l.setDaysCount(2);
                l.setReason("Seasonal flu recovery");
                l.setStatus(LeaveStatus.APPROVED);
                l.setReviewedBy(adminEmail);
                l.setReviewerComment("Get well soon!");
                leaves.save(l);
            });
        }

        if (announcements.count() == 0) {
            Announcement a1 = new Announcement();
            a1.setTitle("Q4 Performance & Goal Check-ins Open");
            a1.setContent("Please schedule your 1:1 career growth review with your reporting manager before the end of this month.");
            a1.setCategory(AnnouncementCategory.HR_POLICY);
            a1.setPinned(true);
            a1.setCreatedBy(adminEmail);
            announcements.save(a1);

            Announcement a2 = new Announcement();
            a2.setTitle("Annual Engineering & Product Townhall");
            a2.setContent("Join us for the roadmap showcase, GenC recognition awards, and Q&A session.");
            a2.setCategory(AnnouncementCategory.EVENT);
            a2.setEventDate(today.plusDays(12));
            a2.setPinned(false);
            a2.setCreatedBy(adminEmail);
            announcements.save(a2);

            Announcement a3 = new Announcement();
            a3.setTitle("New Year Observed Holiday");
            a3.setContent("All offices will remain closed. Remote support rotation applies only to on-call teams.");
            a3.setCategory(AnnouncementCategory.HOLIDAY);
            a3.setEventDate(LocalDate.of(today.getYear() + 1, 1, 1));
            a3.setPinned(false);
            a3.setCreatedBy(adminEmail);
            announcements.save(a3);
        }

        return createdCount;
    }

    private record EmployeeSeed(
        String name, String email, String department, String designation,
        String phone, String location, String managerName, BigDecimal salary,
        EmploymentType type, EmployeeStatus status, int daysAgo
    ) {}
}
