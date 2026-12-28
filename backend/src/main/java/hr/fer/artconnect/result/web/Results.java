package hr.fer.artconnect.result.web;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record Results(
        UUID opportunityId,
        String announcement,
        OffsetDateTime publishedAt,
        OffsetDateTime updatedAt,
        List<Participant> participants
) {
    public record Participant(UserSummary artist, Integer rank) {}

    public record UserSummary(UUID id, String displayName, String avatarUrl, boolean deleted) {}
}
