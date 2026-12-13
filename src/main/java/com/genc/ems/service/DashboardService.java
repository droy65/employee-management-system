package com.genc.ems.service;

import com.genc.ems.dto.AnalyticsDtos.DashboardSummaryResponse;
import com.genc.ems.model.EmployeeStatus;
import com.genc.ems.repository.DashboardJdbcRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

/**
 * Aggregates workforce KPIs and chart series via JDBC analytics queries.
 */
@Service
public class DashboardService {

    private final DashboardJdbcRepository jdbcRepository;

    public DashboardService(DashboardJdbcRepository jdbcRepository) {
        this.jdbcRepository = jdbcRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(boolean includeSalary) {
        LocalDate today = LocalDate.now();
        long total = jdbcRepository.countEmployees();
        long active = jdbcRepository.countEmployeesByStatus(EmployeeStatus.ACTIVE.name());
        long onLeave = jdbcRepository.countEmployeesByStatus(EmployeeStatus.ON_LEAVE.name());
        long presentToday = jdbcRepository.countTodayPresent(today);
        long remoteToday = jdbcRepository.countTodayRemote(today);
        long pendingLeaves = jdbcRepository.countPendingLeaves();

        double rate = active > 0
            ? Math.round((presentToday * 1000.0) / active) / 10.0
            : 0.0;

        return new DashboardSummaryResponse(
            total,
            active,
            onLeave,
            presentToday,
            remoteToday,
            pendingLeaves,
            rate,
            jdbcRepository.fetchDepartmentStats(includeSalary),
            jdbcRepository.fetchAttendanceTrend(today.minusDays(6)),
            jdbcRepository.fetchLeaveBreakdown()
        );
    }
}
