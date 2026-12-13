package com.genc.ems.repository;

import com.genc.ems.model.Employee;
import com.genc.ems.model.EmployeeStatus;
import com.genc.ems.model.EmploymentType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Employee} directory records.
 */
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByEmployeeCodeIgnoreCase(String employeeCode);

    @Query("""
        SELECT e FROM Employee e
        WHERE (:q IS NULL OR :q = '' OR
               LOWER(e.name) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(e.email) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(e.department) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(e.designation) LIKE LOWER(CONCAT('%', :q, '%')) OR
               LOWER(COALESCE(e.location, '')) LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:department IS NULL OR :department = '' OR LOWER(e.department) = LOWER(:department))
          AND (:status IS NULL OR e.status = :status)
          AND (:employmentType IS NULL OR e.employmentType = :employmentType)
        """)
    List<Employee> searchAndFilter(
        @Param("q") String q,
        @Param("department") String department,
        @Param("status") EmployeeStatus status,
        @Param("employmentType") EmploymentType employmentType,
        Sort sort
    );

    @Query("SELECT DISTINCT e.department FROM Employee e ORDER BY e.department ASC")
    List<String> findDistinctDepartments();
}
