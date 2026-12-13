package com.genc.ems.repository;

import com.genc.ems.dto.AnalyticsDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/**
 * JDBC-backed reporting repository using {@link JdbcTemplate} for fast SQL aggregations.
 */
@Repository
public class DashboardJdbcRepository {

    private final JdbcTemplate jdbc;

    public DashboardJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long countEmployees() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM employees", Long.class);
        return count != null ? count : 0L;
    }

    public long countEmployeesByStatus(String status) {
        Long count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM employees WHERE status = ?",
            Long.class,
            status
        );
        return count != null ? count : 0L;
    }

    public long countPendingLeaves() {
        Long count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM leave_requests WHERE status = 'PENDING'",
            Long.class
        );
        return count != null ? count : 0L;
    }

    public long countTodayPresent(LocalDate today) {
        Long count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM attendance WHERE attendance_date = ? AND status IN ('PRESENT', 'LATE', 'REMOTE', 'HALF_DAY')",
            Long.class,
            Date.valueOf(today)
        );
        return count != null ? count : 0L;
    }

    public long countTodayRemote(LocalDate today) {
        Long count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM attendance WHERE attendance_date = ? AND (work_mode = 'REMOTE' OR status = 'REMOTE')",
            Long.class,
            Date.valueOf(today)
        );
        return count != null ? count : 0L;
    }

    public List<DepartmentStat> fetchDepartmentStats(boolean includeSalary) {
        String sql = """
            SELECT department,
                   COUNT(*) AS headcount,
                   SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END) AS active_count,
                   AVG(salary) AS avg_salary
            FROM employees
            GROUP BY department
            ORDER BY headcount DESC, department ASC
            """;

        return jdbc.query(sql, (rs, rowNum) -> {
            BigDecimal avg = rs.getBigDecimal("avg_salary");
            BigDecimal rounded = (includeSalary && avg != null)
                ? avg.setScale(2, RoundingMode.HALF_UP)
                : null;
            return new DepartmentStat(
                rs.getString("department"),
                rs.getLong("headcount"),
                rs.getLong("active_count"),
                rounded
            );
        });
    }

    public List<AttendanceTrendPoint> fetchAttendanceTrend(LocalDate fromDate) {
        String sql = """
            SELECT attendance_date,
                   SUM(CASE WHEN status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END) AS present_count,
                   SUM(CASE WHEN status = 'REMOTE' OR work_mode = 'REMOTE' THEN 1 ELSE 0 END) AS remote_count,
                   SUM(CASE WHEN status = 'ABSENT' THEN 1 ELSE 0 END) AS absent_count,
                   SUM(CASE WHEN status = 'HALF_DAY' THEN 1 ELSE 0 END) AS half_day_count
            FROM attendance
            WHERE attendance_date >= ?
            GROUP BY attendance_date
            ORDER BY attendance_date ASC
            """;

        return jdbc.query(
            sql,
            (rs, rowNum) -> new AttendanceTrendPoint(
                rs.getDate("attendance_date").toLocalDate(),
                rs.getLong("present_count"),
                rs.getLong("remote_count"),
                rs.getLong("absent_count"),
                rs.getLong("half_day_count")
            ),
            Date.valueOf(fromDate)
        );
    }

    public List<LeaveBreakdownStat> fetchLeaveBreakdown() {
        String sql = """
            SELECT status, COUNT(*) AS total
            FROM leave_requests
            GROUP BY status
            ORDER BY total DESC
            """;
        return jdbc.query(
            sql,
            (rs, rowNum) -> new LeaveBreakdownStat(
                rs.getString("status"),
                rs.getLong("total")
            )
        );
    }
}
