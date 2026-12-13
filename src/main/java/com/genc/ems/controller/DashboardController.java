package com.genc.ems.controller;

import com.genc.ems.dto.AnalyticsDtos.DashboardSummaryResponse;
import com.genc.ems.model.Role;
import com.genc.ems.model.User;
import com.genc.ems.service.AuthService;
import com.genc.ems.service.DashboardService;
import com.genc.ems.service.DemoDataService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/**
 * REST endpoints for JDBC dashboard metrics and administrator demo data seeding.
 */
@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboardService;
    private final DemoDataService demoDataService;
    private final AuthService authService;

    public DashboardController(
        DashboardService dashboardService,
        DemoDataService demoDataService,
        AuthService authService
    ) {
        this.dashboardService = dashboardService;
        this.demoDataService = demoDataService;
        this.authService = authService;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummaryResponse summary(Authentication auth) {
        User viewer = authService.findUserByEmail(auth.getName());
        return dashboardService.getSummary(viewer.getRole() == Role.ADMIN);
    }

    @PostMapping("/admin/seed-demo")
    public Map<String, Object> seedDemo(Authentication auth) {
        int created = demoDataService.seedSampleWorkforce(auth.getName());
        String msg = created > 0
            ? "Loaded " + created + " sample employees, attendance logs, leaves, and announcements."
            : "Sample workforce data is already loaded.";
        return Map.of("created", created, "message", msg);
    }
}
