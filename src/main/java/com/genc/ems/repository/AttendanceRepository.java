package com.genc.ems.repository;

import com.genc.ems.model.Attendance;
import com.genc.ems.model.AttendanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Attendance} logs.
 */
public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    List<Attendance> findAllByOrderByDateDescIdDesc();

    List<Attendance> findByEmployeeIdOrderByDateDescIdDesc(Long employeeId);

    Optional<Attendance> findByEmployeeIdAndDate(Long employeeId, LocalDate date);

    boolean existsByEmployeeIdAndDate(Long employeeId, LocalDate date);

    void deleteByEmployeeId(Long employeeId);

    @Query("""
        SELECT a FROM Attendance a
        WHERE (:employeeId IS NULL OR a.employee.id = :employeeId)
          AND (:date IS NULL OR a.date = :date)
          AND (:status IS NULL OR a.status = :status)
        ORDER BY a.date DESC, a.id DESC
        """)
    List<Attendance> filterAttendance(
        @Param("employeeId") Long employeeId,
        @Param("date") LocalDate date,
        @Param("status") AttendanceStatus status
    );
}
