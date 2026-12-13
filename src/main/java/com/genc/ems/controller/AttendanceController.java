package com.genc.ems.controller;

import com.genc.ems.dto.AttendanceDtos.*;
import com.genc.ems.model.AttendanceStatus;
import com.genc.ems.model.User;
import com.genc.ems.service.AttendanceService;
import com.genc.ems.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

/**
 * REST endpoints for attendance logs, admin marking, and employee self check-in/out.
 */
@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;
    private final AuthService authService;

    public AttendanceController(AttendanceService attendanceService, AuthService authService) {
        this.attendanceService = attendanceService;
        this.authService = authService;
    }

    @GetMapping
    public List<AttendanceResponse> list(
        @RequestParam(required = false) Long employeeId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) AttendanceStatus status,
        Authentication auth
    ) {
        User viewer = authService.findUserByEmail(auth.getName());
        return attendanceService.listAttendance(employeeId, date, status, viewer);
    }

    @PostMapping
    public ResponseEntity<AttendanceResponse> mark(
        @Valid @RequestBody AttendanceMarkRequest req,
        Authentication auth
    ) {
        User actor = authService.findUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(attendanceService.markAttendance(req, actor));
    }

    @PostMapping("/check-in")
    public ResponseEntity<AttendanceResponse> checkIn(
        @RequestBody(required = false) CheckInRequest req,
        Authentication auth
    ) {
        User actor = authService.findUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(attendanceService.selfCheckIn(req, actor));
    }

    @PostMapping("/check-out")
    public AttendanceResponse checkOut(Authentication auth) {
        User actor = authService.findUserByEmail(auth.getName());
        return attendanceService.selfCheckOut(actor);
    }
}
