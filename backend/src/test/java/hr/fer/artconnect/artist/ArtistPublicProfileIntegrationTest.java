package hr.fer.artconnect.artist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class ArtistPublicProfileIntegrationTest extends IntegrationTestBase {
    private static final String PATH = "/api/v1/artists/";

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void javnoVraćaProfilIzložbeIPraznaSudjelovanjaBezCsrfTokena() throws Exception {
        UUID artistId = loginAs("ARTIST");
        jdbc.update("INSERT INTO artist_profiles (user_id) VALUES (?)", artistId);
        insertExhibition(artistId, "Starija izložba", 2023, "2025-01-01T10:00:00Z");
        insertExhibition(artistId, "Ranija izložba", 2024, "2025-01-01T10:00:00Z");
        insertExhibition(artistId, "Kasnija izložba", 2024, "2025-01-02T10:00:00Z");

        mockMvc.perform(get(PATH + artistId).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(artistId.toString()))
                .andExpect(jsonPath("$.biography").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.artFields").isEmpty())
                .andExpect(jsonPath("$.links").isEmpty())
                .andExpect(jsonPath("$.pastExhibitions.length()").value(3))
                .andExpect(jsonPath("$.pastExhibitions[0].title").value("Kasnija izložba"))
                .andExpect(jsonPath("$.pastExhibitions[1].title").value("Ranija izložba"))
                .andExpect(jsonPath("$.pastExhibitions[2].title").value("Starija izložba"))
                .andExpect(jsonPath("$.participations").isEmpty());
    }

    @Test
    void vraća404ZaNepostojećegKorisnikaNeumjetnikaINevidljiveStatuse() throws Exception {
        mockMvc.perform(get(PATH + UUID.randomUUID()).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        UUID organizerId = loginAs("ORGANIZER");
        mockMvc.perform(get(PATH + organizerId).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        for (String hiddenStatus : new String[] {"DELETED", "ONBOARDING", "INVITED"}) {
            UUID artistId = loginAs("ARTIST");
            jdbc.update("UPDATE users SET status = ? WHERE id = ?", hiddenStatus, artistId);
            mockMvc.perform(get(PATH + artistId).with(anonymous()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }
    }

    @Test
    void blokiraniUmjetnikNeMozeVidjetiSvojProfilAliAdministratorMoze() throws Exception {
        UUID artistId = loginAs("ARTIST");
        jdbc.update("UPDATE users SET status = 'BLOCKED' WHERE id = ?", artistId);

        mockMvc.perform(get(PATH + artistId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));

        loginAs("ADMIN");
        mockMvc.perform(get(PATH + artistId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(artistId.toString()));
    }

    @Test
    void neispravanUuidVraća404() throws Exception {
        mockMvc.perform(get(PATH + "nije-uuid").with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    @Test
    void objavaRezultataDodajeSudjelovanjeAIspravakBezUmjetnikaGaUklanja() throws Exception {
        UUID artistId = insertUser("ARTIST", "Ana", "ACTIVE");
        UUID otherArtistId = insertUser("ARTIST", "Borna", "ACTIVE");
        UUID organizerId = loginAs("ORGANIZER");
        jdbc.update("INSERT INTO organizer_profiles (user_id, organization_name) VALUES (?, 'Galerija Nova')",
                organizerId);
        Map<String, Object> type = jdbc.queryForMap(
                "SELECT id, code, name FROM opportunity_types WHERE active = true ORDER BY position LIMIT 1");
        UUID opportunityId = insertOpportunity(organizerId, "Bijenale mladih", "SELECTION",
                "2026-11-20T18:00:00Z");
        accepted(opportunityId, artistId);
        accepted(opportunityId, otherArtistId);

        publishResults(opportunityId, """
                {"announcement":"Odabrani radovi","participants":[
                  {"artistId":"%s","rank":1},{"artistId":"%s"}
                ]}
                """.formatted(artistId, otherArtistId));

        JsonNode participations = profile(artistId).get("participations");
        assertThat(participations).hasSize(1);
        JsonNode participation = participations.get(0);
        assertThat(participation.get("opportunityId").asString()).isEqualTo(opportunityId.toString());
        assertThat(participation.get("opportunityTitle").asString()).isEqualTo("Bijenale mladih");
        assertThat(participation.get("opportunityType").get("id").asString()).isEqualTo(type.get("id").toString());
        assertThat(participation.get("opportunityType").get("code").asString()).isEqualTo(type.get("code"));
        assertThat(participation.get("opportunityType").get("name").asString()).isEqualTo(type.get("name"));
        assertThat(participation.get("organizer").get("id").asString()).isEqualTo(organizerId.toString());
        assertThat(participation.get("organizer").get("displayName").asString()).isEqualTo("Test ORGANIZER");
        assertThat(participation.get("organizer").get("organizationName").asString()).isEqualTo("Galerija Nova");
        assertThat(OffsetDateTime.parse(participation.get("eventStart").asString()).toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-11-20T18:00:00Z").toInstant());
        assertThat(participation.get("rank").asInt()).isEqualTo(1);
        mockMvc.perform(get(PATH + otherArtistId).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participations.length()").value(1))
                .andExpect(jsonPath("$.participations[0].rank").value(Matchers.nullValue()));

        publishResults(opportunityId, """
                {"announcement":"Ispravak","participants":[{"artistId":"%s","rank":1}]}
                """.formatted(otherArtistId));

        mockMvc.perform(get(PATH + artistId).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participations").isEmpty());
        mockMvc.perform(get(PATH + otherArtistId).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participations[0].rank").value(1));
    }

    @Test
    void skrivenaPrilikaIPrilikaBlokiranogOrganizatoraSeNeVracajuAArhiviranaOstaje() throws Exception {
        UUID artistId = insertUser("ARTIST", "Ana", "ACTIVE");
        UUID organizerId = insertUser("ORGANIZER", "Ivana", "ACTIVE");
        UUID blockedOrganizerId = insertUser("ORGANIZER", "Marko", "BLOCKED");
        UUID deletedOrganizerId = insertUser("ORGANIZER", "Petra", "DELETED");
        UUID visible = insertOpportunity(organizerId, "Ljetni salon", "FINISHED", "2027-03-05T18:00:00Z");
        UUID hidden = insertOpportunity(organizerId, "Skrivena izložba", "FINISHED", "2027-01-10T18:00:00Z");
        UUID blocked = insertOpportunity(blockedOrganizerId, "Natječaj Marka", "FINISHED", null);
        UUID archived = insertOpportunity(deletedOrganizerId, "Stari natječaj", "FINISHED", "2025-06-01T18:00:00Z");
        UUID withoutDate = insertOpportunity(organizerId, "Radionica keramike", "FINISHED", null);
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true, hidden_at = now() WHERE id = ?", hidden);
        jdbc.update("UPDATE opportunities SET archived = true WHERE id = ?", archived);
        for (UUID opportunityId : new UUID[] {visible, hidden, blocked, archived, withoutDate}) {
            insertParticipation(opportunityId, artistId);
        }

        mockMvc.perform(get(PATH + artistId).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participations.length()").value(3))
                .andExpect(jsonPath("$.participations[0].opportunityTitle").value("Ljetni salon"))
                .andExpect(jsonPath("$.participations[1].opportunityTitle").value("Stari natječaj"))
                .andExpect(jsonPath("$.participations[1].organizer.displayName").value("Obrisani korisnik"))
                .andExpect(jsonPath("$.participations[2].opportunityTitle").value("Radionica keramike"))
                .andExpect(jsonPath("$.participations[2].eventStart").value(Matchers.nullValue()));
    }

    private void insertExhibition(UUID artistId, String title, int year, String createdAt) {
        jdbc.update("""
                INSERT INTO past_exhibitions (id, artist_id, title, year, place, created_at)
                VALUES (?, ?, ?, ?, 'Zagreb', ?::timestamptz)
                """, UUID.randomUUID(), artistId, title, year, createdAt);
    }

    private JsonNode profile(UUID artistId) throws Exception {
        String body = mockMvc.perform(get(PATH + artistId).with(anonymous()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private void publishResults(UUID opportunityId, String body) throws Exception {
        mockMvc.perform(put("/api/v1/opportunities/" + opportunityId + "/results").with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    private UUID insertUser(String role, String displayName, String userStatus) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, id + "@artconnect.test", displayName, role, userStatus,
                "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private UUID insertOpportunity(UUID organizerId, String title, String opportunityStatus, String eventStart) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, event_start)
                VALUES (?, ?, (SELECT id FROM opportunity_types WHERE active = true ORDER BY position LIMIT 1),
                    ?, 'Opis', now() + interval '10 days', 'ONLINE', 'https://example.org', ?, ?::timestamptz)
                """, id, organizerId, title, opportunityStatus, eventStart);
        return id;
    }

    private void accepted(UUID opportunityId, UUID artistId) {
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, 'ACCEPTED')",
                UUID.randomUUID(), opportunityId, artistId);
    }

    private void insertParticipation(UUID opportunityId, UUID artistId) {
        jdbc.update("INSERT INTO participations (id, opportunity_id, artist_id) VALUES (?, ?, ?)",
                UUID.randomUUID(), opportunityId, artistId);
    }
}
