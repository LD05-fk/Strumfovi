package hr.fer.artconnect.result.domain;

import hr.fer.artconnect.auth.domain.UserStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Sudjelovanje umjetnika s podacima prilike, vrste i organizatora, dohvaćeno jednim upitom. */
public record ArtistParticipationRow(
        UUID opportunityId,
        String opportunityTitle,
        UUID typeId,
        String typeCode,
        String typeName,
        UUID organizerId,
        String organizerDisplayName,
        UserStatus organizerStatus,
        String organizationName,
        OffsetDateTime eventStart,
        Short rank,
        OffsetDateTime createdAt) {}
