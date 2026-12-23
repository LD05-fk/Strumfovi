package hr.fer.artconnect.result.domain;

import hr.fer.artconnect.opportunity.domain.Opportunity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Objavljeni rezultati prilike; prilika ima najviše jedan, pa je njezin ID ujedno ključ. */
@Entity
@Table(name = "opportunity_results")
public class OpportunityResult {
    @Id
    private UUID opportunityId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id")
    private Opportunity opportunity;

    // Najviše 10000 znakova provjerava aplikacija, baza ne.
    @Column(nullable = false, columnDefinition = "text")
    private String announcement;

    // Prva objava, ispravak mijenja samo updated_at.
    @Column(nullable = false, updatable = false)
    private OffsetDateTime publishedAt;

    @Column(nullable = false)
    private OffsetDateTime updatedAt;

    protected OpportunityResult() {}

    public static OpportunityResult publish(Opportunity opportunity, String announcement) {
        OpportunityResult result = new OpportunityResult();
        result.opportunity = opportunity;
        result.announcement = announcement;
        return result;
    }

    public void correct(String announcement) {
        this.announcement = announcement;
    }

    @PrePersist
    void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.publishedAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getOpportunityId() {
        return opportunityId;
    }

    public Opportunity getOpportunity() {
        return opportunity;
    }

    public String getAnnouncement() {
        return announcement;
    }

    public OffsetDateTime getPublishedAt() {
        return publishedAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
