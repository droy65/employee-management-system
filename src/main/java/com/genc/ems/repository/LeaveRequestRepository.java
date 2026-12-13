package com.genc.ems.repository;

import com.genc.ems.model.LeaveRequest;
import com.genc.ems.model.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

/**
 * Spring Data JPA repository for {@link LeaveRequest} records.
 */
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findAllByOrderByIdDesc();

    List<LeaveRequest> findByEmployeeIdOrderByIdDesc(Long employeeId);

    void deleteByEmployeeId(Long employeeId);

    @Query("""
        SELECT l FROM LeaveRequest l
        WHERE (:employeeId IS NULL OR l.employee.id = :employeeId)
          AND (:status IS NULL OR l.status = :status)
        ORDER BY l.id DESC
        """)
    List<LeaveRequest> filterLeaves(
        @Param("employeeId") Long employeeId,
        @Param("status") LeaveStatus status
    );
}
