package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

class ApplicationSubmissionIntegrationTest extends IntegrationTestBase {
    private static final String EMPTY = "{\"items\":[]}";

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    @Test
    void umjetnikPredajePrijavuSaSvimVrstamaStavki() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        UUID text = requirement(opportunity, "Motivacijsko pismo", "TEXT", 1, 0);
        UUID link = requirement(opportunity, "Web stranica", "LINK", 1, 1);
        UUID images = requirement(opportunity, "Fotografije", "IMAGES", 2, 2);
        UUID works = requirement(opportunity, "Djela", "PORTFOLIO_WORKS", 1, 3);
        UUID artist = loginAs("ARTIST");
        UUID firstImage = file(artist, "image/jpeg");
        UUID secondImage = file(artist, "image/png");
        UUID artwork = artwork(artist);

        String body = """
                {"items":[
                  {"requirementId":"%s","textValue":"  Pismo  "},
                  {"requirementId":"%s","urlValue":"https://umjetnica.hr"},
                  {"requirementId":"%s","fileId":"%s"},
                  {"requirementId":"%s","fileId":"%s"},
                  {"requirementId":"%s","artworkId":"%s"}
                ]}
                """.formatted(text, link, images, firstImage, images, secondImage, works, artwork);
        var result = submit(opportunity, body).andExpect(status().isCreated());
        String id = read(result, "$.id");
        result.andExpect(header().string("Location", "/api/v1/applications/" + id))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.statusMessage").doesNotExist())
                .andExpect(jsonPath("$.submittedAt").isNotEmpty())
                .andExpect(jsonPath("$.opportunity.id").value(opportunity.toString()))
                .andExpect(jsonPath("$.opportunity.status").value("OPEN"))
                .andExpect(jsonPath("$.artist.id").value(artist.toString()))
                .andExpect(jsonPath("$.artist.deleted").value(false))
                .andExpect(jsonPath("$.items.length()").value(5))
                .andExpect(jsonPath("$.items[0].textValue").value("Pismo"))
                .andExpect(jsonPath("$.items[1].urlValue").value("https://umjetnica.hr"))
                .andExpect(jsonPath("$.items[2].file.id").value(firstImage.toString()))
                .andExpect(jsonPath("$.items[3].file.url").value("/api/v1/files/" + secondImage))
                .andExpect(jsonPath("$.items[4].artwork.id").value(artwork.toString()))
                .andExpect(jsonPath("$.requirements.length()").value(4))
                .andExpect(jsonPath("$.missingRequirementIds").isEmpty())
                .andExpect(jsonPath("$.history.length()").value(1))
                .andExpect(jsonPath("$.history[0].fromStatus").doesNotExist())
                .andExpect(jsonPath("$.history[0].toStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[0].bySystem").value(false));

        UUID applicationId = UUID.fromString(id);
        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, applicationId))
                .isEqualTo("SUBMITTED");
        assertThat(jdbc.queryForList("SELECT position FROM application_items WHERE requirement_id = ? "
                + "ORDER BY position", Integer.class, images)).containsExactly(0, 1);
        assertThat(jdbc.queryForMap("SELECT from_status, to_status, changed_by FROM application_status_history "
                + "WHERE application_id = ?", applicationId))
                .containsEntry("from_status", null).containsEntry("to_status", "SUBMITTED")
                .containsEntry("changed_by", artist);
    }

    @Test
    void neispravneStavkeVracaju400INistaNeSpremaju() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID text = requirement(opportunity, "Motivacijsko pismo", "TEXT", 1, 0);
        loginAs("ARTIST");

        submit(opportunity, EMPTY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("requirements." + text));
        submit(opportunity, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications", Integer.class)).isZero();
    }

    @Test
    void neprijavljenDobiva401AOrganizator403() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer, "OPEN", "now() + interval '10 days'");

        mockMvc.perform(post(path(opportunity)).with(anonymous()).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(EMPTY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ORGANIZER");
        submit(opportunity, EMPTY)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        loginOnboarding();
        submit(opportunity, EMPTY)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ONBOARDING_REQUIRED"));
    }

    @Test
    void nepostojecaIliJavnoNevidljivaPrilikaVraca404() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID hidden = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true WHERE id = ?", hidden);
        UUID archived = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        jdbc.update("UPDATE opportunities SET archived = true WHERE id = ?", archived);
        UUID draft = opportunity(organizer, "PREPARATION", "now() + interval '10 days'");
        loginAs("ARTIST");

        for (UUID opportunity : List.of(UUID.randomUUID(), hidden, archived, draft)) {
            submit(opportunity, EMPTY)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }
    }

    @Test
    void zatvorenaPrilikaProsliRokIPostojecaPrijavaVracaju409() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID closed = opportunity(organizer, "CLOSED", "now() + interval '10 days'");
        UUID expired = opportunity(organizer, "OPEN", "now() - interval '1 minute'");
        UUID open = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        UUID artist = loginAs("ARTIST");
        application(open, artist, "UNDER_REVIEW");

        submit(closed, EMPTY).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("OPPORTUNITY_NOT_OPEN"));
        submit(expired, EMPTY).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DEADLINE_PASSED"));
        submit(open, EMPTY).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ALREADY_APPLIED"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications", Integer.class)).isEqualTo(1);
    }

    @Test
    void ponovnaPrijavaNakonPovlacenjaStvaraNovuPrijavu() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID artist = loginAs("ARTIST");
        UUID withdrawn = application(opportunity, artist, "WITHDRAWN");

        String id = read(submit(opportunity, EMPTY).andExpect(status().isCreated()), "$.id");

        assertThat(UUID.fromString(id)).isNotEqualTo(withdrawn);
        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, withdrawn))
                .isEqualTo("WITHDRAWN");
    }

    @Test
    void dvijeIstovremenePredajeStvarajuJednuPrijavu() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID artist = user("ARTIST");
        var auth = TestPrincipals.authentication(users.findById(artist).orElseThrow());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return mockMvc.perform(post(path(opportunity)).with(authentication(auth)).with(withCsrf())
                                    .contentType(MediaType.APPLICATION_JSON).content(EMPTY))
                            .andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications", Integer.class)).isEqualTo(1);
    }

    private ResultActions submit(UUID opportunityId, String body) throws Exception {
        return mockMvc.perform(post(path(opportunityId)).with(withCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String read(ResultActions result, String path) throws Exception {
        return com.jayway.jsonpath.JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
    }

    private static String path(UUID opportunityId) {
        return "/api/v1/opportunities/" + opportunityId + "/applications";
    }

    private UUID opportunity(UUID organizerId, String status, String deadline) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status)
                VALUES (?, ?, ?, 'Prilika', 'Opis', %s, 'ONLINE', 'https://example.org', ?)
                """.formatted(deadline), id, organizerId, typeId, status);
        return id;
    }

    private UUID requirement(UUID opportunityId, String label, String type, int maxCount, int position) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, opportunityId, label, type, maxCount, position);
        return id;
    }

    private UUID application(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }

    private UUID file(UUID ownerId, String contentType) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'APPLICATION_ATTACHMENT', 'prilog', ?, 1024, ?)
                """, id, ownerId, contentType, "prilozi/" + id);
        return id;
    }

    private UUID artwork(UUID artistId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility)
                VALUES (?, ?, 'Djelo', 2024, 'Ulje', 'PRIVATE')
                """, id, artistId);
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
