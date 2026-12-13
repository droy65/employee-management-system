package com.genc.ems.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Data transfer records for JDBC-powered dashboard analytics and charts.
 */
public final class AnalyticsDtos {

    private AnalyticsDtos() {}

    public record DepartmentStat(
        String department,
        long headcount,
        long activeCount,
        BigDecimal averageSalary
    ) {}

    public record AttendanceTrendPoint(
        LocalDate date,
        long presentCount,
        long remoteCount,
        long absentCount,
        long halfDayCount
    ) {}

    public record LeaveBreakdownStat(
        String status,
        long count
    ) {}

    public record DashboardSummaryResponse(
        long totalEmployees,
        long activeEmployees,
        long onLeaveEmployees,
        long presentToday,
        long remoteToday,
        long pendingLeaves,
        double attendanceRatePercent,
        List<DepartmentStat> departments,
        List<AttendanceTrendPoint> attendanceTrend,
        List<LeaveBreakdownStat> leaveBreakdown
    ) {}
}
