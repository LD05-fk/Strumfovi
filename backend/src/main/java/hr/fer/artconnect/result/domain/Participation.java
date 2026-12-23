package hr.fer.artconnect.result.domain;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/**
 * Sudjelovanje umjetnika u prilici. Baza dopušta najviše jedno po umjetniku i prilici te
 * jedinstven plasman 1-3 unutar prilike, sudionika bez plasmana (NULL) može biti više.
 */
@Entity
@Table(name = "participations")
public class Participation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private Opportunity opportunity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "artist_id", nullable = false)
    private User artist;

    private Short resultRank;

    @Column(nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Participation() {}

    public static Participation create(Opportunity opportunity, User artist, Short resultRank) {
        Participation participation = new Participation();
        participation.opportunity = opportunity;
        participation.artist = artist;
        participation.resultRank = resultRank;
        return participation;
    }

    public void changeRank(Short resultRank) {
        this.resultRank = resultRank;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = OffsetDateTime.now();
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

    public Short getResultRank() {
        return resultRank;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
