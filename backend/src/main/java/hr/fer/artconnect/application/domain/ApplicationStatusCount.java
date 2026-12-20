package hr.fer.artconnect.application.domain;

import java.util.UUID;

/** Broj prijava jedne prilike u jednom statusu. */
public record ApplicationStatusCount(UUID opportunityId, ApplicationStatus status, Long count) {
}
