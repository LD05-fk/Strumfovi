package hr.fer.artconnect.result.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipationRepository extends JpaRepository<Participation, UUID> {
    /** Sudionici jedne prilike (indeks ux_participations_opp_artist). */
    @EntityGraph(attributePaths = "artist")
    List<Participation> findAllByOpportunity_Id(UUID opportunityId);
}
