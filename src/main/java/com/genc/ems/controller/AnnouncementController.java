package com.genc.ems.controller;

import com.genc.ems.dto.AnnouncementDtos.*;
import com.genc.ems.service.AnnouncementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for company announcements and holiday notices.
 */
@RestController
@RequestMapping("/api/announcements")
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @GetMapping
    public List<AnnouncementResponse> list() {
        return announcementService.listAll();
    }

    @PostMapping
    public ResponseEntity<AnnouncementResponse> create(
        @Valid @RequestBody AnnouncementRequest req,
        Authentication auth
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(announcementService.create(req, auth.getName()));
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable Long id) {
        announcementService.delete(id);
        return Map.of("message", "Announcement deleted.");
    }
}
