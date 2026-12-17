package hr.fer.artconnect.opportunity.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpportunityRepository extends JpaRepository<Opportunity, UUID> {
    /**
     * Naredba posla automatskog zatvaranja. Status je doslovna vrijednost, a ne parametar, kako bi planer
     * mogao koristiti djelomični indeks ix_opp_open_deadline ({@code WHERE status = 'OPEN'}).
     */
    String CLOSE_EXPIRED_SQL = "UPDATE opportunities SET status = 'CLOSED', updated_at = :now"
            + " WHERE status = 'OPEN' AND deadline <= :now";

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = CLOSE_EXPIRED_SQL, nativeQuery = true)
    int closeExpired(@Param("now") OffsetDateTime now);

    List<Opportunity> findByOrganizerIdAndStatus(UUID organizerId, OpportunityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT opportunity FROM Opportunity opportunity WHERE opportunity.id = :opportunityId")
    Optional<Opportunity> findByIdForUpdate(@Param("opportunityId") UUID opportunityId);

    @EntityGraph(attributePaths = "type")
    @Query(
            value = """
                    SELECT opportunity FROM Opportunity opportunity
                    WHERE opportunity.organizer.id = :organizerId
                      AND opportunity.archived = :archived
                      AND (:status IS NULL OR opportunity.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(opportunity) FROM Opportunity opportunity
                    WHERE opportunity.organizer.id = :organizerId
                      AND opportunity.archived = :archived
                      AND (:status IS NULL OR opportunity.status = :status)
                    """)
    Page<Opportunity> findOrganizerOpportunities(@Param("organizerId") UUID organizerId,
            @Param("archived") boolean archived, @Param("status") OpportunityStatus status, Pageable pageable);
}
