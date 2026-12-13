package com.genc.ems.controller;

import com.genc.ems.dto.AuthDtos.*;
import com.genc.ems.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/**
 * REST endpoints for authentication status, employee registration, first-run admin bootstrap,
 * current user profile inspection, and password management.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/status")
    public AuthStatusResponse status() {
        return authService.getAuthStatus();
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest req) {
        authService.registerEmployee(req);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of("message", "Registration successful. You can now sign in."));
    }

    @PostMapping("/bootstrap-admin")
    public ResponseEntity<Map<String, String>> bootstrapAdmin(@Valid @RequestBody BootstrapAdminRequest req) {
        authService.bootstrapAdmin(req);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of("message", "Administrator created. Sign in using your admin credentials."));
    }

    @GetMapping("/me")
    public AuthMeResponse me(Authentication authentication) {
        return authService.getCurrentUserDetails(authentication.getName());
    }

    @PutMapping("/change-password")
    public Map<String, String> changePassword(
        Authentication authentication,
        @Valid @RequestBody ChangePasswordRequest req
    ) {
        authService.changePassword(authentication.getName(), req);
        return Map.of("message", "Password updated successfully.");
    }
}
