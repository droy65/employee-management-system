package com.genc.ems.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genc.ems.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmsApiIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository users;
    @Autowired private AttendanceRepository attendance;
    @Autowired private LeaveRequestRepository leaves;
    @Autowired private AnnouncementRepository announcements;
    @Autowired private EmployeeRepository employees;

    @BeforeEach
    void cleanDatabase() {
        leaves.deleteAll();
        attendance.deleteAll();
        announcements.deleteAll();
        users.deleteAll();
        employees.deleteAll();
    }

    @Test
    void fullWorkflowAdminEmployeeAttendanceLeavesAndJdbcAnalytics() throws Exception {
        // 1. Auth status initially needs bootstrap
        mvc.perform(get("/api/auth/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.needsBootstrap").value(true));

        // 2. Bootstrap initial admin
        mvc.perform(post("/api/auth/bootstrap-admin")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                    "email", "admin@peopledesk.io",
                    "password", "Admin@1234",
                    "name", "Priya Admin"
                ))))
            .andExpect(status().isCreated());

        // Second bootstrap must fail with 409 Conflict
        mvc.perform(post("/api/auth/bootstrap-admin")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                    "email", "hacker@peopledesk.io",
                    "password", "Admin@1234"
                ))))
            .andExpect(status().isConflict());

        // 3. Employee self-registration
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                    "name", "Aanya Sharma",
                    "email", "aanya@peopledesk.io",
                    "password", "Welcome@123",
                    "department", "Engineering",
                    "designation", "Software Engineer",
                    "phone", "9876543210",
                    "location", "Bengaluru"
                ))))
            .andExpect(status().isCreated());

        // 4. Validation error returns structured fieldErrors
        mvc.perform(post("/api/employees")
                .with(httpBasic("admin@peopledesk.io", "Admin@1234"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "", "email", "bad-email"))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.email").exists());

        // 5. Role-based access: Employee cannot create employee records
        mvc.perform(post("/api/employees")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                    "name", "Unauthorized",
                    "email", "unauth@peopledesk.io",
                    "department", "IT",
                    "designation", "Analyst",
                    "phone", "9999999999",
                    "joiningDate", LocalDate.now().toString(),
                    "status", "ACTIVE"
                ))))
            .andExpect(status().isForbidden());

        // 6. Search & filter employees
        mvc.perform(get("/api/employees?q=Aanya&department=Engineering")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].name").value("Aanya Sharma"));

        // 7. Employee self check-in and check-out
        mvc.perform(post("/api/attendance/check-in")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("workMode", "REMOTE", "notes", "Sprint planning"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.workMode").value("REMOTE"));

        // Duplicate check-in on same day rejected
        mvc.perform(post("/api/attendance/check-in")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123")))
            .andExpect(status().isBadRequest());

        mvc.perform(post("/api/attendance/check-out")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checkOutTime").isNotEmpty());

        // 8. Leave request & Admin approval
        String leaveBody = mvc.perform(post("/api/leaves")
                .with(httpBasic("aanya@peopledesk.io", "Welcome@123"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                    "leaveType", "ANNUAL",
                    "startDate", LocalDate.now().plusDays(5).toString(),
                    "endDate", LocalDate.now().plusDays(6).toString(),
                    "reason", "Family trip"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.daysCount").value(2))
            .andReturn().getResponse().getContentAsString();

        Long leaveId = mapper.readTree(leaveBody).get("id").asLong();

        mvc.perform(put("/api/leaves/" + leaveId + "/decision")
                .with(httpBasic("admin@peopledesk.io", "Admin@1234"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("status", "APPROVED", "reviewerComment", "Approved"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"));

        // 9. JDBC Dashboard Analytics
        mvc.perform(get("/api/dashboard/summary")
                .with(httpBasic("admin@peopledesk.io", "Admin@1234")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalEmployees").value(2))
            .andExpect(jsonPath("$.remoteToday").value(1))
            .andExpect(jsonPath("$.departments", not(empty())));
    }
}
