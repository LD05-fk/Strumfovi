package hr.fer.artconnect.result.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParticipationRepository extends JpaRepository<Participation, UUID> {
    /** Sudionici jedne prilike (indeks ux_participations_opp_artist). */
    @EntityGraph(attributePaths = "artist")
    List<Participation> findAllByOpportunity_Id(UUID opportunityId);

    /**
     * Javno vidljiva sudjelovanja umjetnika (indeks ix_participations_artist), bez prilika skrivenih
     * od administratora i prilika blokiranih organizatora. Arhivirane prilike ostaju. Poredak bira servis.
     */
    @Query("""
            SELECT new hr.fer.artconnect.result.domain.ArtistParticipationRow(
                opportunity.id, opportunity.title,
                opportunityType.id, opportunityType.code, opportunityType.name,
                organizer.id, organizer.displayName, organizer.status, organizerProfile.organizationName,
                opportunity.eventStart, participation.resultRank, participation.createdAt)
            FROM Participation participation
            JOIN participation.opportunity opportunity
            JOIN opportunity.type opportunityType
            JOIN opportunity.organizer organizer
            LEFT JOIN OrganizerProfile organizerProfile ON organizerProfile.userId = organizer.id
            WHERE participation.artist.id = :artistId
              AND opportunity.hiddenByAdmin = false
              AND organizer.status <> hr.fer.artconnect.auth.domain.UserStatus.BLOCKED
            """)
    List<ArtistParticipationRow> findVisibleByArtistId(@Param("artistId") UUID artistId);

    @Modifying
    @Query("DELETE FROM Participation participation WHERE participation.artist.id = :artistId")
    void deleteAllByArtistId(@Param("artistId") UUID artistId);
}
