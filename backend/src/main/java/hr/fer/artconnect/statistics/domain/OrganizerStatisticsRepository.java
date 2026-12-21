package hr.fer.artconnect.statistics.domain;

import hr.fer.artconnect.opportunity.domain.Opportunity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface OrganizerStatisticsRepository extends Repository<Opportunity, UUID> {
    @Query(value = """
            SELECT af.id AS "artFieldId", af.code AS "code", af.name AS "name",
                   COUNT(a.id) AS "applicationCount"
            FROM opportunities o
            JOIN opportunity_art_fields oaf ON oaf.opportunity_id = o.id
            JOIN art_fields af ON af.id = oaf.art_field_id
            JOIN applications a
              ON a.opportunity_id = o.id
             AND a.status <> 'WITHDRAWN'
            WHERE o.organizer_id = :organizerId
            GROUP BY af.id, af.code, af.name, af.position
            ORDER BY COUNT(a.id) DESC, af.position ASC, af.name ASC
            """, nativeQuery = true)
    List<ArtFieldApplicationCount> countApplicationsByArtField(
            @Param("organizerId") UUID organizerId);

    @Query(value = """
            SELECT COUNT(DISTINCT a.artist_id)
            FROM applications a
            JOIN opportunities o ON o.id = a.opportunity_id
            WHERE o.organizer_id = :organizerId
              AND a.status = 'ACCEPTED'
            """, nativeQuery = true)
    Long countAcceptedArtists(@Param("organizerId") UUID organizerId);

    @Query(value = """
            SELECT o.id AS "opportunityId", o.title AS "title",
                   COUNT(a.id) AS "applicationCount"
            FROM opportunities o
            LEFT JOIN applications a
              ON a.opportunity_id = o.id
             AND a.status <> 'WITHDRAWN'
            WHERE o.organizer_id = :organizerId
            GROUP BY o.id, o.title, o.created_at
            ORDER BY COUNT(a.id) DESC, o.created_at DESC
            """, nativeQuery = true)
    List<OpportunityApplicationCount> countApplicationsByOpportunity(
            @Param("organizerId") UUID organizerId);
}
