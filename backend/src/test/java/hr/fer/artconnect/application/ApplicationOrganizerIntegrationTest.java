package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

class ApplicationOrganizerIntegrationTest extends IntegrationTestBase {
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    @Test
    void popisZadanoIskljucujePovucenePodrzavaStatusSortIRazliciteUloge() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer);
        UUID oldest = application(opportunity, user("ARTIST"), "SUBMITTED", "3 days");
        UUID newest = application(opportunity, user("ARTIST"), "NEEDS_INFO", "2 days");
        UUID withdrawn = application(opportunity, user("ARTIST"), "WITHDRAWN", "1 day");

        loginAsExisting(organizer);
        list(opportunity, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(2))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.pageSize").value(20))
                .andExpect(jsonPath("$.data[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.data[1].id").value(oldest.toString()));

        list(opportunity, "?status=WITHDRAWN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].id").value(withdrawn.toString()));
        list(opportunity, "?status=SUBMITTED&status=NEEDS_INFO&sort=submittedAt")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(2))
                .andExpect(jsonPath("$.data[0].id").value(oldest.toString()))
                .andExpect(jsonPath("$.data[1].id").value(newest.toString()));
        list(opportunity, "?page=0").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        list(opportunity, "?pageSize=101").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        list(opportunity, "?status=UNKNOWN").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        list(opportunity, "?status=").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        list(opportunity, "?sort=createdAt").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        loginAs("ADMIN");
        list(opportunity, "").andExpect(status().isOk()).andExpect(jsonPath("$.meta.total").value(2));
    }

    @Test
    void popisSamoOrganizatoruVlasnikuIliAdministratoruNepostojecaPrilika404() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"));
        UUID anotherOpportunity = opportunity(user("ORGANIZER"));
        UUID missing = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/opportunities/" + opportunity + "/applications").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ARTIST");
        list(opportunity, "").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        loginAs("ORGANIZER");
        list(opportunity, "").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        loginAs("ADMIN");
        list(missing, "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        list(anotherOpportunity, "").andExpect(status().isOk());
    }

    @Test
    void organizatorBiljeziPrijelazePorukePovijestIDecidedAtDokJePrilikaOpen() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer);
        UUID artist = user("ARTIST");
        UUID application = application(opportunity, artist, "SUBMITTED", "1 day");
        loginAsExisting(organizer);

        changeStatus(application, "{\"status\":\"UNDER_REVIEW\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.statusMessage").doesNotExist())
                .andExpect(jsonPath("$.decidedAt").doesNotExist())
                .andExpect(jsonPath("$.history[-1:].fromStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[-1:].toStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.history[-1:].bySystem").value(false));
        assertThat(jdbc.queryForObject("SELECT status_message FROM applications WHERE id = ?",
                String.class, application)).isNull();
        assertThat(jdbc.queryForObject("""
                SELECT changed_by FROM application_status_history
                WHERE application_id = ? AND to_status = 'UNDER_REVIEW'
                """, UUID.class, application)).isEqualTo(organizer);

        changeStatus(application, "{\"status\":\"NEEDS_INFO\",\"message\":\"  Dodajte poveznicu.  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_INFO"))
                .andExpect(jsonPath("$.statusMessage").value("Dodajte poveznicu."))
                .andExpect(jsonPath("$.history[-1:].message").value("Dodajte poveznicu."));
        changeStatus(application, "{\"status\":\"REJECTED\",\"message\":\"  Ne odgovara uvjetima.  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.statusMessage").value("Ne odgovara uvjetima."))
                .andExpect(jsonPath("$.decidedAt").isNotEmpty())
                .andExpect(jsonPath("$.history[-1:].message").value("Ne odgovara uvjetima."));
        assertThat(jdbc.queryForObject("SELECT decided_at IS NOT NULL FROM applications WHERE id = ?",
                Boolean.class, application)).isTrue();
        assertThat(jdbc.queryForObject("SELECT updated_at > now() - interval '1 minute' "
                + "FROM applications WHERE id = ?", Boolean.class, application)).isTrue();
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM application_status_history
                WHERE application_id = ? AND from_status = 'NEEDS_INFO' AND to_status = 'REJECTED'
                  AND message = 'Ne odgovara uvjetima.' AND changed_by = ?
                """, Integer.class, application, organizer)).isEqualTo(1);
        loginAsExisting(artist);
        mockMvc.perform(get("/api/v1/applications/" + application))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusMessage").value("Ne odgovara uvjetima."))
                .andExpect(jsonPath("$.history[-1:].message").value("Ne odgovara uvjetima."));
        loginAsExisting(organizer);
        UUID optionalMessageApplication = application(opportunity, user("ARTIST"), "SUBMITTED", "1 hour");
        changeStatus(optionalMessageApplication, "{\"status\":\"ACCEPTED\",\"message\":\"   \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusMessage").doesNotExist())
                .andExpect(jsonPath("$.decidedAt").isNotEmpty());
        assertThat(jdbc.queryForObject("SELECT status_message FROM applications WHERE id = ?",
                String.class, optionalMessageApplication)).isNull();
        assertThat(jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, opportunity))
                .isEqualTo("OPEN");
    }

    @Test
    void neispravnaPorukaStatusIPrijelazNeMijenjajuPrijavu() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID application = application(opportunity(organizer), user("ARTIST"), "SUBMITTED", "1 day");
        loginAsExisting(organizer);

        changeStatus(application, "{\"status\":\"NEEDS_INFO\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("message"));
        changeStatus(application, "{\"status\":\"REJECTED\",\"message\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("message"));
        changeStatus(application, "{\"status\":\"UNDER_REVIEW\",\"message\":\""
                + "x".repeat(2001) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        changeStatus(application, "{\"status\":\"SUBMITTED\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        changeStatus(application, "{\"status\":\"UNKNOWN\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        changeStatus(application, "{\"status\":\"NEEDS_INFO\",\"message\":\"Nedostaje prijelaz.\"}")
                .andExpect(status().isOk());
        changeStatus(application, "{\"status\":\"NEEDS_INFO\",\"message\":\"Ponovo isti status.\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, application))
                .isEqualTo("NEEDS_INFO");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_status_history WHERE application_id = ?",
                Integer.class, application)).isEqualTo(1);
    }

    @Test
    void promjenaSamoOrganizatoruVlasnikuNeAdministratoruUmjetnikuIliAnonimnom() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID application = application(opportunity(organizer), user("ARTIST"), "SUBMITTED", "1 day");

        mockMvc.perform(post(statusPath(application)).with(anonymous()).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"UNDER_REVIEW\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ARTIST");
        changeStatus(application, "{\"status\":\"UNDER_REVIEW\"}").andExpect(status().isForbidden());
        loginAs("ADMIN");
        changeStatus(application, "{\"status\":\"UNDER_REVIEW\"}").andExpect(status().isForbidden());
        loginAs("ORGANIZER");
        changeStatus(application, "{\"status\":\"UNDER_REVIEW\"}").andExpect(status().isForbidden());

        loginAsExisting(organizer);
        changeStatus(UUID.randomUUID(), "{\"status\":\"UNDER_REVIEW\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, application))
                .isEqualTo("SUBMITTED");
    }

    private ResultActions list(UUID opportunityId, String query) throws Exception {
        return mockMvc.perform(get("/api/v1/opportunities/" + opportunityId + "/applications" + query));
    }

    private ResultActions changeStatus(UUID applicationId, String body) throws Exception {
        return mockMvc.perform(post(statusPath(applicationId)).with(withCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String statusPath(UUID applicationId) {
        return "/api/v1/applications/" + applicationId + "/status";
    }

    private void loginAsExisting(UUID userId) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(userId).orElseThrow()));
    }

    private UUID opportunity(UUID organizerId) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days',
                    'ONLINE', 'https://example.org', 'OPEN')
                """, id, organizerId, typeId);
        return id;
    }

    private UUID application(UUID opportunityId, UUID artistId, String status, String age) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status, created_at, submitted_at)
                VALUES (?, ?, ?, ?, now() - CAST(? AS interval), now() - CAST(? AS interval))
                """, id, opportunityId, artistId, status, age, age);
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
