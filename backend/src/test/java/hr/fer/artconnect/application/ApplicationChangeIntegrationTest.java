package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.web.servlet.ResultActions;

/** Dopuna (PUT) i povlačenje (POST …/withdraw) prijave. */
class ApplicationChangeIntegrationTest extends IntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    @Test
    void dopunaNakonRokaZamjenjujeStavkeIVracaSubmitted() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer, "CLOSED", "now() - interval '1 day'");
        UUID letter = requirement(opportunity, "Motivacijsko pismo", "TEXT", 0);
        UUID images = requirement(opportunity, "Fotografije", "IMAGES", 1);
        UUID artist = loginAs("ARTIST");
        UUID kept = file(artist);
        UUID removed = file(artist);
        UUID added = file(artist);
        UUID application = application(opportunity, artist, "NEEDS_INFO");
        jdbc.update("UPDATE applications SET status_message = 'Dopunite.', "
                + "submitted_at = now() - interval '5 days' WHERE id = ?", application);
        item(application, images, removed);
        UUID keptItem = item(application, images, kept);

        jdbc.update("UPDATE application_requirements SET max_count = 2 WHERE id = ?", images);
        String body = """
                {"items":[
                  {"requirementId":"%s","textValue":"Novo pismo"},
                  {"requirementId":"%s","fileId":"%s"},
                  {"requirementId":"%s","fileId":"%s"}
                ]}
                """.formatted(letter, images, kept, images, added);

        resubmit(application, body).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(application.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.statusMessage").doesNotExist())
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].textValue").value("Novo pismo"))
                .andExpect(jsonPath("$.items[1].file.id").value(kept.toString()))
                .andExpect(jsonPath("$.items[2].file.id").value(added.toString()))
                .andExpect(jsonPath("$.history[-1:].fromStatus").value("NEEDS_INFO"))
                .andExpect(jsonPath("$.history[-1:].toStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[-1:].bySystem").value(false));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_items WHERE file_id = ?",
                Integer.class, removed)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_items WHERE id = ?",
                Integer.class, keptItem)).isZero();
        assertThat(jdbc.queryForObject("SELECT submitted_at > now() - interval '1 minute' FROM applications "
                + "WHERE id = ?", Boolean.class, application)).isTrue();
        assertThat(jdbc.queryForObject("""
                SELECT changed_by FROM application_status_history
                WHERE application_id = ? AND from_status = 'NEEDS_INFO' AND to_status = 'SUBMITTED'
                  AND message IS NULL
                """, UUID.class, application)).isEqualTo(artist);
    }

    @Test
    void neispravnaDopunaVraca400IPrijavaOstajeNepromijenjena() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID letter = requirement(opportunity, "Motivacijsko pismo", "TEXT", 0);
        UUID artist = loginAs("ARTIST");
        UUID application = application(opportunity, artist, "NEEDS_INFO");
        UUID foreignFile = file(user("ARTIST"));

        resubmit(application, """
                {"items":[{"requirementId":"%s","fileId":"%s"}]}
                """.formatted(letter, foreignFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        resubmit(application, "{\"items\":[]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("requirements." + letter));

        assertThat(statusOf(application)).isEqualTo("NEEDS_INFO");
        assertThat(historyCount(application)).isZero();
    }

    @Test
    void datotekaDrugePrijaveNijeDopustenaPriDopuni() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        UUID images = requirement(opportunity, "Fotografije", "IMAGES", 0);
        UUID artist = loginAs("ARTIST");
        UUID shared = file(artist);
        UUID other = application(opportunity(organizer, "OPEN", "now() + interval '10 days'"), artist, "SUBMITTED");
        item(other, requirement(opportunity, "Drugo", "IMAGES", 1), shared);
        UUID application = application(opportunity, artist, "NEEDS_INFO");

        resubmit(application, """
                {"items":[{"requirementId":"%s","fileId":"%s"}]}
                """.formatted(images, shared))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("items[0].fileId"));
    }

    @Test
    void dopunaIzStatusaRazlicitogOdNeedsInfoVraca409() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID artist = loginAs("ARTIST");
        for (String from : new String[] {"SUBMITTED", "UNDER_REVIEW", "ACCEPTED", "REJECTED", "WITHDRAWN"}) {
            jdbc.update("DELETE FROM applications");
            UUID application = application(opportunity, artist, from);
            // Neispravno tijelo: 409 ima prednost pred 400.
            resubmit(application, "{\"items\":[{\"requirementId\":\"" + UUID.randomUUID() + "\"}]}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
            assertThat(statusOf(application)).isEqualTo(from);
        }
    }

    @Test
    void dopunuSmijeSamoUmjetnikVlasnik() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer, "OPEN", "now() + interval '10 days'");
        UUID application = application(opportunity, user("ARTIST"), "NEEDS_INFO");

        mockMvc.perform(put(path(application)).with(anonymous()).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAsExisting(organizer);
        resubmit(application, "{\"items\":[]}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        for (String role : new String[] {"ARTIST", "ADMIN"}) {
            loginAs(role);
            resubmit(application, "{\"items\":[]}").andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }

        loginAs("ARTIST");
        for (String id : new String[] {UUID.randomUUID().toString(), "nije-uuid"}) {
            mockMvc.perform(put("/api/v1/applications/" + id).with(withCsrf())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }
        assertThat(statusOf(application)).isEqualTo("NEEDS_INFO");
    }

    @Test
    void povlacenjeZadrzavaStavkeIDopustaNovuPrijavu() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "OPEN", "now() + interval '10 days'");
        UUID images = requirement(opportunity, "Fotografije", "IMAGES", 0);
        UUID artist = loginAs("ARTIST");
        UUID attachment = file(artist);
        UUID application = application(opportunity, artist, "UNDER_REVIEW");
        item(application, images, attachment);

        withdraw(application).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WITHDRAWN"))
                .andExpect(jsonPath("$.statusMessage").doesNotExist())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].file.id").value(attachment.toString()))
                .andExpect(jsonPath("$.missingRequirementIds").isEmpty())
                .andExpect(jsonPath("$.history[-1:].fromStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.history[-1:].toStatus").value("WITHDRAWN"));
        assertThat(jdbc.queryForObject("SELECT changed_by FROM application_status_history "
                + "WHERE application_id = ? AND to_status = 'WITHDRAWN'", UUID.class, application)).isEqualTo(artist);

        UUID newFile = file(artist);
        mockMvc.perform(post("/api/v1/opportunities/" + opportunity + "/applications").with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"requirementId\":\"" + images + "\",\"fileId\":\"" + newFile + "\"}]}"))
                .andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications WHERE artist_id = ?",
                Integer.class, artist)).isEqualTo(2);
    }

    @Test
    void povlacenjeIzSvakogNeodlucenogStatusaAIzZavrsnogVraca409() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "SELECTION", "now() - interval '1 day'");
        UUID artist = loginAs("ARTIST");
        for (String from : new String[] {"SUBMITTED", "NEEDS_INFO"}) {
            UUID application = application(opportunity, artist, from);
            withdraw(application).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("WITHDRAWN"));
        }
        for (String from : new String[] {"ACCEPTED", "REJECTED", "WITHDRAWN"}) {
            jdbc.update("DELETE FROM applications WHERE status <> 'WITHDRAWN'");
            UUID application = application(opportunity, artist, from);
            withdraw(application).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
            assertThat(statusOf(application)).isEqualTo(from);
            assertThat(historyCount(application)).isZero();
        }
    }

    @Test
    void povucSmijeSamoUmjetnikVlasnik() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID application = application(opportunity(organizer, "OPEN", "now() + interval '10 days'"),
                user("ARTIST"), "SUBMITTED");

        mockMvc.perform(post(path(application) + "/withdraw").with(anonymous()).with(withCsrf()))
                .andExpect(status().isUnauthorized());
        loginAsExisting(organizer);
        withdraw(application).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        for (String role : new String[] {"ARTIST", "ADMIN"}) {
            loginAs(role);
            withdraw(application).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }
        loginAs("ARTIST");
        withdraw(UUID.randomUUID()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        assertThat(statusOf(application)).isEqualTo("SUBMITTED");
    }

    private ResultActions resubmit(UUID applicationId, String body) throws Exception {
        return mockMvc.perform(put(path(applicationId)).with(withCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions withdraw(UUID applicationId) throws Exception {
        return mockMvc.perform(post(path(applicationId) + "/withdraw").with(withCsrf()));
    }

    private static String path(UUID applicationId) {
        return "/api/v1/applications/" + applicationId;
    }

    private String statusOf(UUID applicationId) {
        return jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, applicationId);
    }

    private int historyCount(UUID applicationId) {
        return jdbc.queryForObject("SELECT count(*) FROM application_status_history WHERE application_id = ?",
                Integer.class, applicationId);
    }

    private void loginAsExisting(UUID userId) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(userId).orElseThrow()));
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

    private UUID requirement(UUID opportunityId, String label, String type, int position) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, ?, ?, 1, ?)
                """, id, opportunityId, label, type, position);
        return id;
    }

    private UUID application(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }

    private UUID item(UUID applicationId, UUID requirementId, UUID fileId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, file_id, position)
                VALUES (?, ?, ?, ?, (SELECT count(*) FROM application_items WHERE application_id = ?))
                """, id, applicationId, requirementId, fileId, applicationId);
        return id;
    }

    private UUID file(UUID ownerId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'APPLICATION_ATTACHMENT', 'prilog.png', 'image/png', 1024, ?)
                """, id, ownerId, "prilozi/" + id);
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
