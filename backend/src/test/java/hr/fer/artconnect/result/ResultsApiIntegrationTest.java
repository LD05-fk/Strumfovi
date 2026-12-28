package hr.fer.artconnect.result;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

class ResultsApiIntegrationTest extends IntegrationTestBase {
    private static final String OPPORTUNITIES = "/api/v1/opportunities";
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean(name = "geocodingClock") Clock clock;

    private UUID ownerId;
    private UUID opportunityId;
    private UUID typeId;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(NOW);
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        ownerId = loginAs("ORGANIZER");
        typeId = jdbc.queryForObject(
                "SELECT id FROM opportunity_types WHERE active = true LIMIT 1", UUID.class);
        opportunityId = opportunity(ownerId, "SELECTION");
    }

    @Test
    void objavljujeSudionikeUFinishedIDetaljPrilikeVraćaHasResults() throws Exception {
        UUID second = user("ARTIST", "Borna");
        UUID first = user("ARTIST", "Ana");
        accepted(opportunityId, first);
        accepted(opportunityId, second);

        mockMvc.perform(get(OPPORTUNITIES + "/" + opportunityId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasResults").value(false));

        publish("""
                {"announcement":"Odabrani radovi","participants":[
                  {"artistId":"%s","rank":2},{"artistId":"%s","rank":1}
                ]}
                """.formatted(second, first))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.opportunityId").value(opportunityId.toString()))
                .andExpect(jsonPath("$.announcement").value("Odabrani radovi"))
                .andExpect(jsonPath("$.publishedAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.participants[0].artist.id").value(first.toString()))
                .andExpect(jsonPath("$.participants[0].rank").value(1))
                .andExpect(jsonPath("$.participants[1].artist.displayName").value("Borna"))
                .andExpect(jsonPath("$.participants[1].rank").value(2));

        assertThat(statusOf(opportunityId)).isEqualTo("FINISHED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isEqualTo(2);
        mockMvc.perform(get(OPPORTUNITIES + "/" + opportunityId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasResults").value(true));
        mockMvc.perform(get(OPPORTUNITIES + "/" + opportunityId + "/results").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants.length()").value(2));
    }

    @Test
    void ispravakMijenjaSudionikeIPlasmaneCuvaVrijemePrveObjave() throws Exception {
        UUID first = user("ARTIST", "Ana");
        UUID second = user("ARTIST", "Borna");
        UUID removed = user("ARTIST", "Cvita");
        UUID added = user("ARTIST", "Dora");
        for (UUID artist : List.of(first, second, removed, added)) {
            accepted(opportunityId, artist);
        }
        publish("""
                {"announcement":"Prva objava","participants":[
                  {"artistId":"%s","rank":1},{"artistId":"%s","rank":2},{"artistId":"%s","rank":3}
                ]}
                """.formatted(first, second, removed)).andExpect(status().isOk());
        String publishedAt = jdbc.queryForObject(
                "SELECT published_at::text FROM opportunity_results WHERE opportunity_id = ?",
                String.class, opportunityId);
        when(clock.instant()).thenReturn(NOW.plusSeconds(60));

        publish("""
                {"announcement":"Ispravak","participants":[
                  {"artistId":"%s","rank":2},{"artistId":"%s","rank":1},{"artistId":"%s"}
                ]}
                """.formatted(first, second, added))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcement").value("Ispravak"))
                .andExpect(jsonPath("$.participants.length()").value(3))
                .andExpect(jsonPath("$.participants[0].artist.id").value(second.toString()))
                .andExpect(jsonPath("$.participants[1].artist.id").value(first.toString()))
                .andExpect(jsonPath("$.participants[2].artist.id").value(added.toString()))
                .andExpect(jsonPath("$.participants[2].rank").value(org.hamcrest.Matchers.nullValue()));

        assertThat(jdbc.queryForObject(
                "SELECT published_at::text FROM opportunity_results WHERE opportunity_id = ?",
                String.class, opportunityId)).isEqualTo(publishedAt);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isEqualTo(3);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM participations WHERE opportunity_id = ? AND artist_id = ?
                """, Integer.class, opportunityId, removed)).isZero();
        assertThat(jdbc.queryForObject("""
                SELECT result_rank FROM participations WHERE opportunity_id = ? AND artist_id = ?
                """, Short.class, opportunityId, first)).isEqualTo((short) 2);
        assertThat(jdbc.queryForObject("""
                SELECT result_rank FROM participations WHERE opportunity_id = ? AND artist_id = ?
                """, Short.class, opportunityId, second)).isEqualTo((short) 1);
        assertThat(jdbc.queryForObject(
                "SELECT updated_at > published_at FROM opportunity_results WHERE opportunity_id = ?",
                Boolean.class, opportunityId)).isTrue();
    }

    @Test
    void nepostojecaPrilikaJe404DrugiOrganizatorUmjetnikINeprijavljeniSuOdbijeni() throws Exception {
        String emptyParticipants = "{\"announcement\":\"Objava\",\"participants\":[]}";
        mockMvc.perform(put(OPPORTUNITIES + "/" + opportunityId + "/results")
                        .with(anonymous()).with(withCsrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(emptyParticipants))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ORGANIZER");
        publish(emptyParticipants).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        loginAs("ARTIST");
        publish(emptyParticipants).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        loginOnboarding();
        publish(emptyParticipants).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ONBOARDING_REQUIRED"));

        loginAsExisting(ownerId);
        publishTo(UUID.randomUUID(), emptyParticipants).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        mockMvc.perform(put(OPPORTUNITIES + "/" + opportunityId + "/results")
                        .contentType(MediaType.APPLICATION_JSON).content(emptyParticipants))
                .andExpect(status().isForbidden());

        assertThat(statusOf(opportunityId)).isEqualTo("SELECTION");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results", Integer.class)).isZero();
    }

    @Test
    void objavaPrihvacaAnnouncementOdNajvise10000ZnakovaIPrazanPopis() throws Exception {
        var response = publish("{\"announcement\":\"" + "a".repeat(10000) + "\",\"participants\":[]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants").isEmpty())
                .andReturn();
        assertThat(objectMapper.readTree(response.getResponse().getContentAsString())
                .get("announcement").asString()).hasSize(10000);

        assertThat(statusOf(opportunityId)).isEqualTo("FINISHED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations", Integer.class)).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PREPARATION", "OPEN", "CLOSED"})
    void statusIzvanSelectionIFinishedVraca409BezPromjena(String statusValue) throws Exception {
        jdbc.update("UPDATE opportunities SET status = ? WHERE id = ?", statusValue, opportunityId);

        publish("{\"announcement\":\"Objava\",\"participants\":[]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));

        assertThat(statusOf(opportunityId)).isEqualTo(statusValue);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations", Integer.class)).isZero();
    }

    @Test
    void odbijaNeprihvaceneIObrisaneUmjetnikeBezIzmjena() throws Exception {
        UUID rejected = user("ARTIST", "Odbijeni");
        UUID withdrawn = user("ARTIST", "Povuceni");
        UUID deleted = user("ARTIST", "Obrisani");
        application(opportunityId, rejected, "REJECTED");
        application(opportunityId, withdrawn, "WITHDRAWN");
        application(opportunityId, deleted, "ACCEPTED");
        jdbc.update("UPDATE users SET status = 'DELETED', display_name = 'Obrisani korisnik', "
                + "avatar_url = NULL WHERE id = ?",
                deleted);

        publish("""
                {"announcement":"Objava","participants":[
                  {"artistId":"%s"},{"artistId":"%s"},{"artistId":"%s"}
                ]}
                """.formatted(rejected, withdrawn, deleted))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PARTICIPANT_NOT_ACCEPTED"))
                .andExpect(jsonPath("$.error.details[*].field").isArray())
                .andExpect(jsonPath("$.error.details[0].field").value("participants[0].artistId"))
                .andExpect(jsonPath("$.error.details[1].field").value("participants[1].artistId"))
                .andExpect(jsonPath("$.error.details[2].field").value("participants[2].artistId"));

        assertThat(statusOf(opportunityId)).isEqualTo("SELECTION");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations", Integer.class)).isZero();
    }

    @Test
    void validacijaVracaTacnePutanjeZaAnnouncementBrojSudionikaIDuplikate() throws Exception {
        UUID first = user("ARTIST", "Ana");
        UUID second = user("ARTIST", "Borna");
        accepted(opportunityId, first);
        accepted(opportunityId, second);

        publish("{\"announcement\":\"   \",\"participants\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("announcement"));
        publish("{\"announcement\":\"" + "a".repeat(10001) + "\",\"participants\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("announcement"));
        for (int rank : new int[] {0, 4}) {
            publish("{\"announcement\":\"Objava\",\"participants\":[{\"artistId\":\"" + first
                    + "\",\"rank\":" + rank + "}]}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("participants[0].rank"));
        }

        publish("""
                {"announcement":"Objava","participants":[
                  {"artistId":"%s","rank":1},{"artistId":"%s","rank":2},
                  {"artistId":"%s","rank":3},{"artistId":"%s","rank":2}
                ]}
                """.formatted(first, second, first, second))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[*].field")
                        .value(org.hamcrest.Matchers.containsInAnyOrder(
                                "participants[2].artistId", "participants[3].artistId",
                                "participants[3].rank")));

        String tooMany = "{\"announcement\":\"Objava\",\"participants\":["
                + String.join(",", java.util.Collections.nCopies(501, "{\"artistId\":\"" + first + "\"}"))
                + "]}";
        publish(tooMany).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("participants"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results", Integer.class)).isZero();
    }

    @Test
    void archivedResultsAreVisibleOnlyToApplicantArtistAndMissingOrInvisibleResultsAre404() throws Exception {
        UUID artist = user("ARTIST", "Umjetnik");
        accepted(opportunityId, artist);
        publish("{\"announcement\":\"Javno\",\"participants\":[]}")
                .andExpect(status().isOk());
        jdbc.update("UPDATE opportunities SET archived = true WHERE id = ?", opportunityId);

        mockMvc.perform(get(OPPORTUNITIES + "/" + opportunityId + "/results").with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        loginAsExisting(artist);
        mockMvc.perform(get(OPPORTUNITIES + "/" + opportunityId + "/results"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcement").value("Javno"));

        UUID noResults = opportunity(ownerId, "SELECTION");
        mockMvc.perform(get(OPPORTUNITIES + "/" + noResults + "/results").with(anonymous()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(OPPORTUNITIES + "/" + UUID.randomUUID() + "/results").with(anonymous()))
                .andExpect(status().isNotFound());
    }

    @Test
    void uredivanjeIArhiviranjeNakonObjaveVracajuHasResultsTrue() throws Exception {
        publish("{\"announcement\":\"Objava\",\"participants\":[]}").andExpect(status().isOk());
        UUID fieldId = jdbc.queryForObject("SELECT id FROM art_fields WHERE active = true LIMIT 1", UUID.class);

        mockMvc.perform(put(OPPORTUNITIES + "/" + opportunityId).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Nova prilika","description":"Opis","typeId":"%s","artFieldIds":["%s"],
                                 "deadline":"2027-01-10T10:00:00Z",
                                 "location":{"type":"ONLINE","onlineUrl":"https://example.org"}}
                                """.formatted(typeId, fieldId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasResults").value(true));
        mockMvc.perform(post(OPPORTUNITIES + "/" + opportunityId + "/archive").with(withCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true))
                .andExpect(jsonPath("$.hasResults").value(true));
    }

    @Test
    void nekonzistentnaStanjaOdbijajuZahtjevIPisuUpozorenjeBezPrepisivanja() throws Exception {
        UUID artist = user("ARTIST", "Ana");
        accepted(opportunityId, artist);
        jdbc.update("INSERT INTO opportunity_results (opportunity_id, announcement) VALUES (?, 'Staro')",
                opportunityId);

        publish("{\"announcement\":\"Novo\",\"participants\":[]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        assertThat(jdbc.queryForObject(
                "SELECT announcement FROM opportunity_results WHERE opportunity_id = ?", String.class,
                opportunityId)).isEqualTo("Staro");
        assertThat(statusOf(opportunityId)).isEqualTo("SELECTION");

        jdbc.update("DELETE FROM opportunity_results WHERE opportunity_id = ?", opportunityId);
        jdbc.update("UPDATE opportunities SET status = 'FINISHED' WHERE id = ?", opportunityId);
        publish("{\"announcement\":\"Novo\",\"participants\":[]}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results", Integer.class)).isZero();
        assertThat(statusOf(opportunityId)).isEqualTo("FINISHED");
    }

    @Test
    void paralelnePrveObjaveSeSerijalizirajuIUspijuBezDuplogRezultata() throws Exception {
        UUID artist = user("ARTIST", "Ana");
        accepted(opportunityId, artist);
        String body = "{\"announcement\":\"Objava\",\"participants\":[{\"artistId\":\""
                + artist + "\",\"rank\":1}]}";
        var organizerAuthentication = TestPrincipals.authentication(users.findById(ownerId).orElseThrow());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> concurrentPublish(start, organizerAuthentication, body));
            Future<Integer> second = executor.submit(() -> concurrentPublish(start, organizerAuthentication, body));
            start.countDown();

            assertThat(first.get(30, TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(second.get(30, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            executor.shutdownNow();
        }

        assertThat(statusOf(opportunityId)).isEqualTo("FINISHED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM opportunity_results WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM participations WHERE opportunity_id = ?",
                Integer.class, opportunityId)).isEqualTo(1);
    }

    private ResultActions publish(String body) throws Exception {
        return publishTo(opportunityId, body);
    }

    private ResultActions publishTo(UUID id, String body) throws Exception {
        return mockMvc.perform(put(OPPORTUNITIES + "/" + id + "/results").with(withCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private UUID opportunity(UUID organizer, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days',
                    'ONLINE', 'https://example.org', ?)
                """, id, organizer, typeId, status);
        return id;
    }

    private UUID user(String role, String displayName) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, ?, ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", displayName, role,
                "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private void accepted(UUID opportunity, UUID artist) {
        application(opportunity, artist, "ACCEPTED");
    }

    private void application(UUID opportunity, UUID artist, String status) {
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), opportunity, artist, status);
    }

    private String statusOf(UUID opportunity) {
        return jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, opportunity);
    }

    private void loginAsExisting(UUID userId) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(userId).orElseThrow()));
    }

    private int concurrentPublish(CountDownLatch start,
            org.springframework.security.core.Authentication organizerAuthentication, String body) throws Exception {
        start.await();
        return mockMvc.perform(put(OPPORTUNITIES + "/" + opportunityId + "/results")
                        .with(authentication(organizerAuthentication)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getStatus();
    }
}
