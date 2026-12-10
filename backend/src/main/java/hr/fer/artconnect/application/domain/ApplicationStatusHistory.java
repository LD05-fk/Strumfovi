package hr.fer.artconnect.application.domain;

import hr.fer.artconnect.auth.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Zapis jednog prijelaza statusa prijave. {@code changedBy} je NULL kad je promjenu napravio sustav. */
@Entity
@Table(name = "application_status_history")
public class ApplicationStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private ApplicationStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ApplicationStatus toStatus;

    @Column(columnDefinition = "text")
    private String message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime changedAt;

    protected ApplicationStatusHistory() {}

    public static ApplicationStatusHistory record(Application application, ApplicationStatus fromStatus,
            ApplicationStatus toStatus, String message, User changedBy) {
        ApplicationStatusHistory history = new ApplicationStatusHistory();
        history.application = application;
        history.fromStatus = fromStatus;
        history.toStatus = toStatus;
        history.message = message;
        history.changedBy = changedBy;
        return history;
    }

    @PrePersist
    void onCreate() {
        this.changedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public Application getApplication() {
        return application;
    }

    public ApplicationStatus getFromStatus() {
        return fromStatus;
    }

    public ApplicationStatus getToStatus() {
        return toStatus;
    }

    public String getMessage() {
        return message;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public OffsetDateTime getChangedAt() {
        return changedAt;
    }
}
