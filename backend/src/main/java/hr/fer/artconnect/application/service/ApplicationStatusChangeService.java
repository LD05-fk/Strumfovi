package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.web.ApplicationDto;
import hr.fer.artconnect.application.web.ApplicationStatusChange;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationStatusChangeService {
    private final ApplicationRepository applications;
    private final ApplicationStatusService statusHistory;
    private final ApplicationQueryService queries;
    private final CurrentUserProvider currentUser;
    private final ApplicationStatusPolicy policy;
    private final Clock clock;

    public ApplicationStatusChangeService(ApplicationRepository applications, ApplicationStatusService statusHistory,
            ApplicationQueryService queries, CurrentUserProvider currentUser, ApplicationStatusPolicy policy,
            @Qualifier("geocodingClock") Clock clock) {
        this.applications = applications;
        this.statusHistory = statusHistory;
        this.queries = queries;
        this.currentUser = currentUser;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public ApplicationDto changeStatus(UUID applicationId, ApplicationStatusChange input) {
        User organizer = currentUser.getCurrentUser();
        Application application = applications.findByIdForUpdate(applicationId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Prijava nije pronađena."));
        if (!application.getOpportunity().getOrganizer().getId().equals(organizer.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Možete mijenjati samo prijave na vlastite prilike.");
        }

        ApplicationStatus from = application.getStatus();
        ApplicationStatus to = input.status().toApplicationStatus();
        String message = normalizedMessage(input, to);
        policy.validate(from, to);
        OffsetDateTime now = OffsetDateTime.now(clock);
        application.changeStatus(to, message, now);
        statusHistory.recordTransition(application, from, message, organizer);
        return queries.toDto(application);
    }

    private static String normalizedMessage(ApplicationStatusChange input, ApplicationStatus status) {
        String message = input.message() == null ? null : input.message().trim();
        boolean required = status == ApplicationStatus.NEEDS_INFO || status == ApplicationStatus.REJECTED;
        if (required && (message == null || message.isEmpty())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Neki podaci nisu ispravni.",
                    List.of(new FieldIssue("message", "Poruka je obavezna za ovaj status.")));
        }
        return message == null || message.isEmpty() ? null : message;
    }
}
