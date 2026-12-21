package hr.fer.artconnect.report.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MonthlyReportRepository extends JpaRepository<MonthlyReport, UUID> {
    Optional<MonthlyReport> findByPeriodMonth(LocalDate periodMonth);

    // Svaki podupit vraća dva broja u jednom redu. Svih šest brojki nastaje iz istog stanja baze.
    // Na sukobu mjeseca mijenjamo brojke i podatke o generiranju, a postojeći ID ostaje isti.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO monthly_reports (
                id, period_month, new_artists, total_artists, new_opportunities, total_opportunities,
                new_applications, total_applications, generated_at, generated_by
            )
            SELECT :id, :periodMonth, artists.new_count, artists.total_count,
                   opportunities.new_count, opportunities.total_count,
                   applications.new_count, applications.total_count, :generatedAt, NULL
            FROM (
                SELECT COUNT(*) FILTER (WHERE created_at >= :start) AS new_count,
                       COUNT(*) AS total_count
                FROM users
                WHERE role = 'ARTIST' AND status IN ('ACTIVE', 'BLOCKED') AND created_at < :end
            ) artists
            CROSS JOIN (
                SELECT COUNT(*) FILTER (WHERE published_at >= :start) AS new_count,
                       COUNT(*) AS total_count
                FROM opportunities
                WHERE published_at < :end
            ) opportunities
            CROSS JOIN (
                SELECT COUNT(*) FILTER (WHERE created_at >= :start) AS new_count,
                       COUNT(*) AS total_count
                FROM applications
                WHERE created_at < :end
            ) applications
            ON CONFLICT (period_month) DO UPDATE SET
                new_artists = EXCLUDED.new_artists,
                total_artists = EXCLUDED.total_artists,
                new_opportunities = EXCLUDED.new_opportunities,
                total_opportunities = EXCLUDED.total_opportunities,
                new_applications = EXCLUDED.new_applications,
                total_applications = EXCLUDED.total_applications,
                generated_at = EXCLUDED.generated_at,
                generated_by = EXCLUDED.generated_by
            """, nativeQuery = true)
    void upsertAutomaticReport(@Param("id") UUID id, @Param("periodMonth") LocalDate periodMonth,
            @Param("start") Instant start, @Param("end") Instant end, @Param("generatedAt") Instant generatedAt);
}
