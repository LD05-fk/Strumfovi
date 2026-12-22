package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationStatus;

/** Statusi koje organizator smije poslati kao cilj odluke. */
public enum ApplicationDecisionStatus {
    UNDER_REVIEW,
    NEEDS_INFO,
    ACCEPTED,
    REJECTED;

    public ApplicationStatus toApplicationStatus() {
        return ApplicationStatus.valueOf(name());
    }
}
