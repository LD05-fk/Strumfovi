package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Shema ApplicationSummary: redak popisa prijava, bez stavki, zahtjeva i povijesti. */
public record ApplicationSummaryDto(
        UUID id,
        ApplicationStatus status,
        String statusMessage,
        OffsetDateTime submittedAt,
        OffsetDateTime decidedAt,
        ApplicationDto.OpportunityRef opportunity,
        ApplicationDto.UserSummary artist
) {
}
