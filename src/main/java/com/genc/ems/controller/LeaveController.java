package com.genc.ems.controller;

import com.genc.ems.dto.LeaveDtos.*;
import com.genc.ems.model.LeaveStatus;
import com.genc.ems.model.User;
import com.genc.ems.service.AuthService;
import com.genc.ems.service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * REST endpoints for submitting, listing, cancelling, and deciding leave requests.
 */
@RestController
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveService leaveService;
    private final AuthService authService;

    public LeaveController(LeaveService leaveService, AuthService authService) {
        this.leaveService = leaveService;
        this.authService = authService;
    }

    @GetMapping
    public List<LeaveResponse> list(
        @RequestParam(required = false) Long employeeId,
        @RequestParam(required = false) LeaveStatus status,
        Authentication auth
    ) {
        User viewer = authService.findUserByEmail(auth.getName());
        return leaveService.listLeaves(employeeId, status, viewer);
    }

    @PostMapping
    public ResponseEntity<LeaveResponse> apply(
        @Valid @RequestBody LeaveApplyRequest req,
        Authentication auth
    ) {
        User actor = authService.findUserByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveService.applyLeave(req, actor));
    }

    @PutMapping("/{id}/decision")
    public LeaveResponse decide(
        @PathVariable Long id,
        @Valid @RequestBody LeaveDecisionRequest req,
        Authentication auth
    ) {
        User admin = authService.findUserByEmail(auth.getName());
        return leaveService.decideLeave(id, req, admin);
    }

    @PutMapping("/{id}/cancel")
    public LeaveResponse cancel(@PathVariable Long id, Authentication auth) {
        User actor = authService.findUserByEmail(auth.getName());
        return leaveService.cancelLeave(id, actor);
    }
}
