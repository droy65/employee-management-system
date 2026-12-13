package com.genc.ems.service;

import com.genc.ems.dto.AttendanceDtos.*;
import com.genc.ems.model.*;
import com.genc.ems.repository.AttendanceRepository;
import com.genc.ems.repository.EmployeeRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Business logic for daily attendance tracking, self check-in/out, and filtering.
 */
@Service
public class AttendanceService {

    private final AttendanceRepository records;
    private final EmployeeRepository employees;

    public AttendanceService(AttendanceRepository records, EmployeeRepository employees) {
        this.records = records;
        this.employees = employees;
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> listAttendance(Long employeeId, LocalDate date, AttendanceStatus status, User viewer) {
        Long scopedEmployeeId = viewer.getRole() == Role.ADMIN
            ? employeeId
            : requireLinkedEmployee(viewer).getId();

        return records.filterAttendance(scopedEmployeeId, date, status).stream()
            .map(AttendanceResponse::from)
            .toList();
    }

    @Transactional
    public AttendanceResponse markAttendance(AttendanceMarkRequest req, User actor) {
        Employee target = employees.findById(req.employeeId())
            .orElseThrow(() -> new NoSuchElementException("Employee not found"));

        if (actor.getRole() != Role.ADMIN) {
            Employee own = requireLinkedEmployee(actor);
            if (!own.getId().equals(target.getId())) {
                throw new AccessDeniedException("Employees can only record their own attendance.");
            }
        }

        LocalDate date = req.date() != null ? req.date() : LocalDate.now();
        if (records.existsByEmployeeIdAndDate(target.getId(), date)) {
            throw new IllegalArgumentException("Attendance is already marked for this employee on " + date);
        }

        Attendance record = new Attendance();
        record.setEmployee(target);
        record.setDate(date);
        record.setStatus(req.status());
        record.setWorkMode(req.workMode() != null ? req.workMode() : WorkMode.ONSITE);
        record.setCheckInTime(req.checkInTime());
        record.setCheckOutTime(req.checkOutTime());
        record.setNotes(req.notes() != null ? req.notes().trim() : null);

        return AttendanceResponse.from(records.save(record));
    }

    @Transactional
    public AttendanceResponse selfCheckIn(CheckInRequest req, User actor) {
        Employee employee = requireLinkedEmployee(actor);
        LocalDate today = LocalDate.now();
        if (records.existsByEmployeeIdAndDate(employee.getId(), today)) {
            throw new IllegalArgumentException("You have already checked in today (" + today + ").");
        }

        LocalTime now = LocalTime.now().withNano(0);
        WorkMode mode = req != null && req.workMode() != null ? req.workMode() : WorkMode.ONSITE;
        AttendanceStatus status = mode == WorkMode.REMOTE
            ? AttendanceStatus.REMOTE
            : (now.isAfter(LocalTime.of(9, 45)) ? AttendanceStatus.LATE : AttendanceStatus.PRESENT);

        Attendance record = new Attendance();
        record.setEmployee(employee);
        record.setDate(today);
        record.setStatus(status);
        record.setWorkMode(mode);
        record.setCheckInTime(now);
        record.setNotes(req != null && req.notes() != null ? req.notes().trim() : null);

        return AttendanceResponse.from(records.save(record));
    }

    @Transactional
    public AttendanceResponse selfCheckOut(User actor) {
        Employee employee = requireLinkedEmployee(actor);
        LocalDate today = LocalDate.now();
        Attendance record = records.findByEmployeeIdAndDate(employee.getId(), today)
            .orElseThrow(() -> new IllegalArgumentException("No check-in record found for today (" + today + ")."));

        if (record.getCheckOutTime() != null) {
            throw new IllegalArgumentException("You have already checked out today.");
        }
        record.setCheckOutTime(LocalTime.now().withNano(0));
        return AttendanceResponse.from(records.save(record));
    }

    private Employee requireLinkedEmployee(User user) {
        if (user.getEmployee() == null) {
            throw new IllegalArgumentException("Your account is not linked to an employee profile.");
        }
        return user.getEmployee();
    }
}
