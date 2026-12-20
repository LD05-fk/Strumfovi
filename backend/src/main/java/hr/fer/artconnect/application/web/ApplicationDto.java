package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Shema Application: sažetak prijave uz stavke, trenutne zahtjeve prilike i povijest statusa. */
public record ApplicationDto(
        UUID id,
        ApplicationStatus status,
        String statusMessage,
        OffsetDateTime submittedAt,
        OffsetDateTime decidedAt,
        OpportunityRef opportunity,
        UserSummary artist,
        List<ApplicationItemDto> items,
        List<RequirementDto> requirements,
        List<UUID> missingRequirementIds,
        List<StatusHistoryEntry> history
) {
    public record OpportunityRef(UUID id, String title, OpportunityStatus status, OffsetDateTime eventStart) {
    }

    public record UserSummary(UUID id, String displayName, String avatarUrl, boolean deleted) {
    }

    public record StatusHistoryEntry(ApplicationStatus fromStatus, ApplicationStatus toStatus, String message,
            OffsetDateTime changedAt, boolean bySystem) {
    }
}
