package hr.fer.artconnect.statistics;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class OrganizerStatisticsIntegrationTest extends IntegrationTestBase {
    private static final String STATISTICS = "/api/v1/me/statistics";

    @Autowired JdbcTemplate jdbc;

    private final List<UUID> createdArtFields = new ArrayList<>();

    @AfterEach
    void removeCreatedArtFields() {
        for (UUID id : createdArtFields) {
            jdbc.update("DELETE FROM opportunity_art_fields WHERE art_field_id = ?", id);
            jdbc.update("DELETE FROM art_fields WHERE id = ?", id);
        }
        createdArtFields.clear();
    }

    @Test
    void agregiraSamoPodatkeOrganizatoraIPostujePravilaBrojanja() throws Exception {
        UUID organizer = loginAs("ORGANIZER");
        UUID otherOrganizer = user("ORGANIZER");
        UUID firstField = artField("Prvo područje", 1, false);
        UUID secondField = artField("Drugo područje", 2, true);

        UUID archivedPreparation = opportunity(organizer, "Arhivirana priprema", "PREPARATION", true,
                "2026-12-01T10:00:00Z");
        attachField(archivedPreparation, firstField);
        attachField(archivedPreparation, secondField);
        UUID acceptedArtist = user("ARTIST");
        UUID submittedArtist = user("ARTIST");
        application(archivedPreparation, acceptedArtist, "ACCEPTED");
        application(archivedPreparation, submittedArtist, "SUBMITTED");
        application(archivedPreparation, user("ARTIST"), "WITHDRAWN");

        UUID secondOpportunity = opportunity(organizer, "Druga prilika", "OPEN", false,
                "2026-12-02T10:00:00Z");
        attachField(secondOpportunity, firstField);
        application(secondOpportunity, acceptedArtist, "ACCEPTED");
        application(secondOpportunity, user("ARTIST"), "WITHDRAWN");
        jdbc.update("UPDATE users SET status = 'DELETED' WHERE id = ?", acceptedArtist);

        UUID withdrawnOnly = opportunity(organizer, "Samo povučena", "CLOSED", false,
                "2026-12-03T10:00:00Z");
        attachField(withdrawnOnly, secondField);
        application(withdrawnOnly, user("ARTIST"), "WITHDRAWN");

        UUID noApplications = opportunity(organizer, "Bez prijava", "PREPARATION", false,
                "2026-12-04T10:00:00Z");

        UUID otherOrganizerOpportunity = opportunity(otherOrganizer, "Tuđa prilika", "OPEN", false,
                "2026-12-05T10:00:00Z");
        attachField(otherOrganizerOpportunity, firstField);
        application(otherOrganizerOpportunity, user("ARTIST"), "ACCEPTED");

        getStatistics().andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedArtists").value(1))
                .andExpect(jsonPath("$.applicationsByArtField.length()").value(2))
                .andExpect(jsonPath("$.applicationsByArtField[0].artField.id").value(firstField.toString()))
                .andExpect(jsonPath("$.applicationsByArtField[0].count").value(3))
                .andExpect(jsonPath("$.applicationsByArtField[1].artField.id").value(secondField.toString()))
                .andExpect(jsonPath("$.applicationsByArtField[1].count").value(2))
                .andExpect(jsonPath("$.applicationsByOpportunity.length()").value(4))
                .andExpect(jsonPath("$.applicationsByOpportunity[0].opportunityId").value(
                        archivedPreparation.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[0].count").value(2))
                .andExpect(jsonPath("$.applicationsByOpportunity[1].opportunityId").value(
                        secondOpportunity.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[1].count").value(1))
                .andExpect(jsonPath("$.applicationsByOpportunity[2].opportunityId").value(
                        noApplications.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[2].count").value(0))
                .andExpect(jsonPath("$.applicationsByOpportunity[3].opportunityId").value(
                        withdrawnOnly.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[3].count").value(0));
    }

    @Test
    void sortiraPodrucjaIPrilikePremaDodatnimKriterijima() throws Exception {
        UUID organizer = loginAs("ORGANIZER");
        UUID fieldLater = artField("Kasnije", 5, true);
        UUID fieldFirst = artField("Prvo", 1, true);
        UUID fieldNameTie = artField("Zadnje ime", 1, true);

        UUID older = opportunity(organizer, "Starija", "OPEN", false, "2026-12-01T10:00:00Z");
        UUID newer = opportunity(organizer, "Novija", "OPEN", false, "2026-12-02T10:00:00Z");
        attachField(older, fieldLater);
        attachField(newer, fieldFirst);
        attachField(newer, fieldNameTie);
        application(older, user("ARTIST"), "SUBMITTED");
        application(newer, user("ARTIST"), "SUBMITTED");

        getStatistics().andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationsByArtField[0].artField.id").value(fieldFirst.toString()))
                .andExpect(jsonPath("$.applicationsByArtField[1].artField.id").value(fieldNameTie.toString()))
                .andExpect(jsonPath("$.applicationsByArtField[2].artField.id").value(fieldLater.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[0].opportunityId").value(
                        newer.toString()))
                .andExpect(jsonPath("$.applicationsByOpportunity[1].opportunityId").value(older.toString()));
    }

    @Test
    void organizatorBezPrilikaDobivaPrazneNizoveINulu() throws Exception {
        loginAs("ORGANIZER");

        getStatistics().andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationsByArtField").isEmpty())
                .andExpect(jsonPath("$.acceptedArtists").value(0))
                .andExpect(jsonPath("$.applicationsByOpportunity").isEmpty());
    }

    @Test
    void organizatorKojiCekaOdobrenjeImaPristup() throws Exception {
        UUID organizer = loginAs("ORGANIZER");
        jdbc.update("UPDATE users SET organizer_approval = 'PENDING' WHERE id = ?", organizer);

        getStatistics().andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationsByArtField").isEmpty())
                .andExpect(jsonPath("$.acceptedArtists").value(0))
                .andExpect(jsonPath("$.applicationsByOpportunity").isEmpty());
    }

    @Test
    void odbijaNeprijavljeneKorisnikeIoneBezUlogeOrganizatora() throws Exception {
        mockMvc.perform(get(STATISTICS).with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        for (String role : new String[] {"ARTIST", "ADMIN"}) {
            loginAs(role);
            getStatistics().andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }

        loginOnboarding();
        getStatistics().andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ONBOARDING_REQUIRED"));
    }

    private org.springframework.test.web.servlet.ResultActions getStatistics() throws Exception {
        return mockMvc.perform(get(STATISTICS));
    }

    private UUID opportunity(UUID organizerId, String title, String status, boolean archived, String createdAt) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (
                    id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, archived, created_at
                ) VALUES (?, ?, ?, ?, 'Opis', now() + interval '10 days',
                    'ONLINE', 'https://example.org', ?, ?, ?)
                """, id, organizerId, typeId, title, status, archived, OffsetDateTime.parse(createdAt));
        return id;
    }

    private UUID artField(String name, int position, boolean active) {
        UUID id = UUID.randomUUID();
        String code = "stat-" + UUID.randomUUID().toString().replace("-", "");
        jdbc.update("""
                INSERT INTO art_fields (id, code, name, active, position)
                VALUES (?, ?, ?, ?, ?)
                """, id, code, name + " " + id, active, position);
        createdArtFields.add(id);
        return id;
    }

    private void attachField(UUID opportunityId, UUID artFieldId) {
        jdbc.update("INSERT INTO opportunity_art_fields (opportunity_id, art_field_id) VALUES (?, ?)",
                opportunityId, artFieldId);
    }

    private UUID application(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }

    private UUID user(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Test korisnik', ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", role, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }
}
