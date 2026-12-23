package hr.fer.artconnect.admin.web;

import hr.fer.artconnect.application.web.ApplicationDto;
import java.time.OffsetDateTime;
import java.util.UUID;

public record HiddenContent(
        HiddenContentType type,
        UUID id,
        String title,
        ApplicationDto.UserSummary owner,
        OffsetDateTime hiddenAt) {
}
