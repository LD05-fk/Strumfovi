package hr.fer.artconnect.application.domain;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Opportunity;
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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "applications")
public class Application {
    private static final Set<ApplicationStatus> WITHDRAWABLE = EnumSet.of(
            ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_INFO);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private Opportunity opportunity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private User artist;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ApplicationStatus status = ApplicationStatus.SUBMITTED;

    @Column(columnDefinition = "text")
    private String statusMessage;

    // Zadnja (ponovna) predaja; created_at ostaje na prvoj i po njemu se broji mjesečni izvještaj.
    @Column(nullable = false)
    private OffsetDateTime submittedAt;

    private OffsetDateTime decidedAt;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    protected Application() {}

    public static Application create(Opportunity opportunity, User artist) {
        Application application = new Application();
        application.opportunity = opportunity;
        application.artist = artist;
        application.status = ApplicationStatus.SUBMITTED;
        return application;
    }

    /**
     * Dopuna i ponovna predaja, samo iz NEEDS_INFO: status se vraća na SUBMITTED, a submitted_at
     * pokazuje na zadnju predaju.
     */
    public void resubmit() {
        if (status != ApplicationStatus.NEEDS_INFO) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Dopuniti možete samo prijavu za koju je zatražena dopuna.");
        }
        this.status = ApplicationStatus.SUBMITTED;
        this.statusMessage = null;
        this.submittedAt = OffsetDateTime.now();
    }

    /** Povlačenje prije odluke; ACCEPTED, REJECTED i WITHDRAWN su završna stanja. */
    public void withdraw() {
        if (!WITHDRAWABLE.contains(status)) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION, "Ovu prijavu više nije moguće povući.");
        }
        this.status = ApplicationStatus.WITHDRAWN;
        this.statusMessage = null;
    }

    public void changeStatus(ApplicationStatus newStatus, String message, OffsetDateTime now) {
        this.status = newStatus;
        this.statusMessage = message;
        if (newStatus == ApplicationStatus.ACCEPTED || newStatus == ApplicationStatus.REJECTED) {
            this.decidedAt = now;
        }
    }

    public void changeStatus(ApplicationStatus newStatus, String message) {
        changeStatus(newStatus, message, OffsetDateTime.now());
    }

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.submittedAt == null) {
            this.submittedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public Opportunity getOpportunity() {
        return opportunity;
    }

    public User getArtist() {
        return artist;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    public OffsetDateTime getSubmittedAt() {
        return submittedAt;
    }

    public OffsetDateTime getDecidedAt() {
        return decidedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
