package hr.fer.artconnect.report.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Spremljene brojke za jedan kalendarski mjesec. */
@Entity
@Table(name = "monthly_reports")
public class MonthlyReport {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Prvi dan označava cijeli mjesec. Baza provjerava datum i njegovu jedinstvenost.
    @Column(name = "period_month", nullable = false)
    private LocalDate periodMonth;

    // Nove brojke odnose se na taj mjesec, a ukupne na stanje do njegovog kraja.
    @Column(name = "new_artists", nullable = false)
    private int newArtists;

    @Column(name = "total_artists", nullable = false)
    private int totalArtists;

    @Column(name = "new_opportunities", nullable = false)
    private int newOpportunities;

    @Column(name = "total_opportunities", nullable = false)
    private int totalOpportunities;

    @Column(name = "new_applications", nullable = false)
    private int newApplications;

    @Column(name = "total_applications", nullable = false)
    private int totalApplications;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    // Dovoljan je ID korisnika. Automatski izvještaj ima null, a ostale ID-jeve provjerava baza.
    @Column(name = "generated_by")
    private UUID generatedBy;

    protected MonthlyReport() {}

    /** Prima već izračunate brojke i vrijeme generiranja. */
    public MonthlyReport(LocalDate periodMonth, int newArtists, int totalArtists,
                         int newOpportunities, int totalOpportunities, int newApplications,
                         int totalApplications, Instant generatedAt, UUID generatedBy) {
        this.periodMonth = periodMonth;
        this.newArtists = newArtists;
        this.totalArtists = totalArtists;
        this.newOpportunities = newOpportunities;
        this.totalOpportunities = totalOpportunities;
        this.newApplications = newApplications;
        this.totalApplications = totalApplications;
        this.generatedAt = generatedAt;
        this.generatedBy = generatedBy;
    }

    public UUID getId() {
        return id;
    }

    public LocalDate getPeriodMonth() {
        return periodMonth;
    }

    public int getNewArtists() {
        return newArtists;
    }

    public int getTotalArtists() {
        return totalArtists;
    }

    public int getNewOpportunities() {
        return newOpportunities;
    }

    public int getTotalOpportunities() {
        return totalOpportunities;
    }

    public int getNewApplications() {
        return newApplications;
    }

    public int getTotalApplications() {
        return totalApplications;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }

    public UUID getGeneratedBy() {
        return generatedBy;
    }
}
