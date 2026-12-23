package hr.fer.artconnect.admin.domain;

import hr.fer.artconnect.admin.web.HiddenContentType;
import java.time.OffsetDateTime;
import java.util.UUID;

public record HiddenContentRow(
        HiddenContentType type,
        UUID id,
        String title,
        UUID ownerId,
        String ownerDisplayName,
        String ownerAvatarUrl,
        boolean ownerDeleted,
        OffsetDateTime hiddenAt) {
}
