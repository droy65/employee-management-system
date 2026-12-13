package com.genc.ems.service;

import com.genc.ems.dto.AnnouncementDtos.*;
import com.genc.ems.model.Announcement;
import com.genc.ems.model.AnnouncementCategory;
import com.genc.ems.repository.AnnouncementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Service for publishing and reading organization announcements and holiday notices.
 */
@Service
public class AnnouncementService {

    private final AnnouncementRepository repository;

    public AnnouncementService(AnnouncementRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> listAll() {
        return repository.findAllByOrderByPinnedDescCreatedAtDesc().stream()
            .map(AnnouncementResponse::from)
            .toList();
    }

    @Transactional
    public AnnouncementResponse create(AnnouncementRequest req, String authorEmail) {
        Announcement a = new Announcement();
        a.setTitle(req.title().trim());
        a.setContent(req.content().trim());
        a.setCategory(req.category() != null ? req.category() : AnnouncementCategory.COMPANY);
        a.setEventDate(req.eventDate());
        a.setPinned(req.pinned());
        a.setCreatedBy(authorEmail);
        return AnnouncementResponse.from(repository.save(a));
    }

    @Transactional
    public void delete(Long id) {
        Announcement existing = repository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Announcement not found"));
        repository.delete(existing);
    }
}
