package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.auth.domain.User;
import org.springframework.stereotype.Service;

/**
 * Jedino mjesto zapisa prijelaza statusa prijave u application_status_history. Ovdje će se spojiti
 * obavijesti o promjeni statusa (NOTIF-01-BE1).
 */
@Service
public class ApplicationStatusService {
    private final ApplicationStatusHistoryRepository history;

    public ApplicationStatusService(ApplicationStatusHistoryRepository history) {
        this.history = history;
    }

    /**
     * @param fromStatus status prije prijelaza, {@code null} pri prvoj predaji
     * @param changedBy korisnik koji je promijenio status, {@code null} kad je to napravio sustav
     */
    public ApplicationStatusHistory recordTransition(Application application, ApplicationStatus fromStatus,
            String message, User changedBy) {
        return history.save(ApplicationStatusHistory.record(
                application, fromStatus, application.getStatus(), message, changedBy));
    }
}
