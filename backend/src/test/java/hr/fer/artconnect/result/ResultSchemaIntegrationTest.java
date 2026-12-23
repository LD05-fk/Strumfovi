package hr.fer.artconnect.result;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.catalog.domain.OpportunityTypeRepository;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.result.domain.OpportunityResult;
import hr.fer.artconnect.result.domain.OpportunityResultRepository;
import hr.fer.artconnect.result.domain.Participation;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Shema rezultata (RES-01-DB): mapiranje entiteta i ograničenja koja baza mora sama provoditi. */
class ResultSchemaIntegrationTest extends IntegrationTestBase {
    @Autowired OpportunityResultRepository results;
    @Autowired ParticipationRepository participations;
    @Autowired OpportunityRepository opportunities;
    @Autowired UserRepository users;
    @Autowired OpportunityTypeRepository types;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @Test
    @Transactional
    void spremaRezultatISudionikeAIspravakNeMijenjaVrijemeObjave() {
        Opportunity opportunity = opportunities.findById(opportunityId()).orElseThrow();
        User winner = user();
        User second = user();
        User participant = user();
        results.save(OpportunityResult.publish(opportunity, "Hvala svima na prijavama!"));
        participations.save(Participation.create(opportunity, winner, (short) 1));
        participations.save(Participation.create(opportunity, second, (short) 2));
        participations.save(Participation.create(opportunity, participant, null));
        entityManager.flush();
        entityManager.clear();

        OpportunityResult published = results.findById(opportunity.getId()).orElseThrow();
        assertThat(published.getAnnouncement()).isEqualTo("Hvala svima na prijavama!");
        assertThat(published.getPublishedAt()).isNotNull();
        assertThat(published.getUpdatedAt()).isEqualTo(published.getPublishedAt());
        assertThat(participations.findAllByOpportunity_Id(opportunity.getId()))
                .allSatisfy(p -> assertThat(p.getCreatedAt()).isNotNull())
                .extracting(p -> p.getArtist().getId(), Participation::getResultRank)
                .containsExactlyInAnyOrder(
                        tuple(winner.getId(), (short) 1),
                        tuple(second.getId(), (short) 2),
                        tuple(participant.getId(), null));

        OffsetDateTime publishedAt = published.getPublishedAt();
        published.correct("Ispravljena objava");
        entityManager.flush();
        entityManager.clear();

        OpportunityResult corrected = results.findById(opportunity.getId()).orElseThrow();
        assertThat(corrected.getAnnouncement()).isEqualTo("Ispravljena objava");
        assertThat(corrected.getPublishedAt()).isEqualTo(publishedAt);
        assertThat(corrected.getUpdatedAt()).isAfter(publishedAt);
    }

    @Test
    void dopustaJedanRezultatPoPrilici() {
        UUID opportunityId = opportunityId();
        insertResult(opportunityId);

        assertThatThrownBy(() -> insertResult(opportunityId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("pk_opportunity_results");
    }

    @Test
    void umjetnikSudjelujeNajviseJednomUPrilici() {
        UUID opportunityId = opportunityId();
        UUID artistId = userId("ARTIST");
        insertParticipation(opportunityId, artistId, null);

        assertThatThrownBy(() -> insertParticipation(opportunityId, artistId, 1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_participations_opp_artist");

        // Isti umjetnik smije sudjelovati u drugoj prilici.
        insertParticipation(opportunityId(), artistId, null);
        assertThat(countParticipations("artist_id", artistId)).isEqualTo(2);
    }

    @Test
    void plasmanJeJedinstvenUPriliciASudionikaBezPlasmanaMozeBitiVise() {
        UUID opportunityId = opportunityId();
        insertParticipation(opportunityId, userId("ARTIST"), 1);

        assertThatThrownBy(() -> insertParticipation(opportunityId, userId("ARTIST"), 1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_participations_opp_rank");

        insertParticipation(opportunityId, userId("ARTIST"), null);
        insertParticipation(opportunityId, userId("ARTIST"), null);
        // Isti plasman u drugoj prilici je dopušten.
        insertParticipation(opportunityId(), userId("ARTIST"), 1);
        assertThat(countParticipations("opportunity_id", opportunityId)).isEqualTo(3);
    }

    @Test
    void odbijaPlasmanIzvanRaspona() {
        UUID opportunityId = opportunityId();

        assertThatThrownBy(() -> insertParticipation(opportunityId, userId("ARTIST"), 0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_participations_result_rank");
        assertThatThrownBy(() -> insertParticipation(opportunityId, userId("ARTIST"), 4))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_participations_result_rank");
    }

    @Test
    void brisanjePriliceIliUmjetnikaBriseNjihovePodatke() {
        UUID opportunityId = opportunityId();
        UUID otherOpportunityId = opportunityId();
        UUID artistId = userId("ARTIST");
        insertResult(opportunityId);
        insertParticipation(opportunityId, artistId, 1);
        insertParticipation(otherOpportunityId, artistId, null);
        insertParticipation(otherOpportunityId, userId("ARTIST"), 2);

        jdbc.update("DELETE FROM opportunities WHERE id = ?", opportunityId);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isZero();
        assertThat(countParticipations("opportunity_id", opportunityId)).isZero();
        assertThat(countParticipations("opportunity_id", otherOpportunityId)).isEqualTo(2);

        jdbc.update("DELETE FROM users WHERE id = ?", artistId);

        assertThat(countParticipations("artist_id", artistId)).isZero();
        assertThat(countParticipations("opportunity_id", otherOpportunityId)).isEqualTo(1);
    }

    private User user() {
        return users.findById(userId("ARTIST")).orElseThrow();
    }

    private UUID userId(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Test rezultata', ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", role, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private UUID opportunityId() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                        location_type, online_url, status)
                VALUES (?, ?, ?, 'Izložba', 'Opis', now() - interval '10 days',
                        'ONLINE', 'https://example.org/event', 'SELECTION')
                """, id, userId("ORGANIZER"), types.findAll().getFirst().getId());
        return id;
    }

    private void insertResult(UUID opportunityId) {
        jdbc.update("INSERT INTO opportunity_results (opportunity_id, announcement) VALUES (?, 'Rezultati')",
                opportunityId);
    }

    private void insertParticipation(UUID opportunityId, UUID artistId, Integer rank) {
        jdbc.update("INSERT INTO participations (id, opportunity_id, artist_id, result_rank) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), opportunityId, artistId, rank);
    }

    private int countParticipations(String column, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM participations WHERE " + column + " = ?",
                Integer.class, id);
    }
}
