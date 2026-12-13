package com.genc.ems.dto;

import com.genc.ems.model.Announcement;
import com.genc.ems.model.AnnouncementCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Data transfer records for company announcements and holiday notices.
 */
public final class AnnouncementDtos {

    private AnnouncementDtos() {}

    public record AnnouncementRequest(
        @NotBlank(message = "Announcement title is required")
        @Size(min = 3, max = 140)
        String title,

        @NotBlank(message = "Announcement content is required")
        @Size(min = 5, max = 1000)
        String content,

        AnnouncementCategory category,

        LocalDate eventDate,

        boolean pinned
    ) {}

    public record AnnouncementResponse(
        Long id,
        String title,
        String content,
        AnnouncementCategory category,
        LocalDate eventDate,
        boolean pinned,
        String createdBy,
        LocalDateTime createdAt
    ) {
        public static AnnouncementResponse from(Announcement a) {
            return new AnnouncementResponse(
                a.getId(),
                a.getTitle(),
                a.getContent(),
                a.getCategory(),
                a.getEventDate(),
                a.isPinned(),
                a.getCreatedBy(),
                a.getCreatedAt()
            );
        }
    }
}
