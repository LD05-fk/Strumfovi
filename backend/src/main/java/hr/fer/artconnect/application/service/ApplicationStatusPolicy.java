package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import java.util.EnumSet;
import org.springframework.stereotype.Component;

/** Pravila dopuštenih prijelaza statusa koje može pokrenuti organizator. */
@Component
public class ApplicationStatusPolicy {
    public boolean allows(ApplicationStatus from, ApplicationStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return switch (from) {
            case SUBMITTED -> EnumSet.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_INFO,
                    ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED).contains(to);
            case UNDER_REVIEW -> EnumSet.of(ApplicationStatus.NEEDS_INFO,
                    ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED).contains(to);
            case NEEDS_INFO -> to == ApplicationStatus.REJECTED;
            case ACCEPTED, REJECTED, WITHDRAWN -> false;
        };
    }

    public void validate(ApplicationStatus from, ApplicationStatus to) {
        if (!allows(from, to)) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Prijelaz statusa prijave nije dopušten.");
        }
    }
}
