package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

class UserRoleChangeIntegrationTest extends IntegrationTestBase {
    private static final String USERS = "/api/v1/admin/users";

    @Autowired JdbcTemplate jdbc;
    @Autowired JdbcIndexedSessionRepository sessions;

    @Test
    void promjenaOrganizatoraUUmjetnikaZatvaraSamoOtvorenePrilikeIStaraSesijaBivaOdbijena() throws Exception {
        UUID organizerId = loginAs("ORGANIZER");
        Cookie organizerCookie = sessionCookie();
        jdbc.update("INSERT INTO organizer_profiles (user_id, organization_name) VALUES (?, ?)",
                organizerId, "Galerija koja ostaje");
        UUID firstOpen = insertOpportunity(organizerId, "OPEN");
        UUID secondOpen = insertOpportunity(organizerId, "OPEN");
        UUID preparation = insertOpportunity(organizerId, "PREPARATION");

        UUID adminId = loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();
        mockMvc.perform(get("/api/v1/me").cookie(organizerCookie)).andExpect(status().isOk());

        mockMvc.perform(post(USERS + "/{userId}/role", organizerId)
                        .cookie(adminCookie).with(withCsrf()).contentType("application/json")
                        .content("{\"role\":\"ARTIST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizerId.toString()))
                .andExpect(jsonPath("$.displayName").value("Test ORGANIZER"))
                .andExpect(jsonPath("$.email").value(organizerId + "@artconnect.test"))
                .andExpect(jsonPath("$.role").value("ARTIST"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.organizationName").value("Galerija koja ostaje"))
                .andExpect(jsonPath("$.organizerApproval").value(nullValue()));

        assertThat(opportunityStatus(firstOpen)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(secondOpen)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(preparation)).isEqualTo("PREPARATION");
        assertThat(jdbc.queryForObject("SELECT organizer_approval FROM users WHERE id = ?",
                String.class, organizerId)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM organizer_profiles WHERE user_id = ?",
                Integer.class, organizerId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM artist_profiles WHERE user_id = ?",
                Integer.class, organizerId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM artist_profiles
                WHERE user_id = ? AND biography IS NULL AND artist_statement IS NULL
                """, Integer.class, organizerId)).isEqualTo(1);

        mockMvc.perform(get("/api/v1/me").cookie(organizerCookie)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ADMIN");
    }

    @Test
    void promjenaUmjetnikaUOrganizatoraPovlaciSamoNeodlucenePrijaveIPisePovijest() throws Exception {
        UUID organizerId = loginAs("ORGANIZER");
        UUID[] opportunities = new UUID[6];
        String[] statuses = {"SUBMITTED", "UNDER_REVIEW", "NEEDS_INFO", "ACCEPTED", "REJECTED", "WITHDRAWN"};
        for (int i = 0; i < opportunities.length; i++) {
            opportunities[i] = insertOpportunity(organizerId, "PREPARATION");
        }
        UUID artistId = loginAs("ARTIST");
        Cookie artistCookie = sessionCookie();
        jdbc.update("INSERT INTO artist_profiles (user_id) VALUES (?)", artistId);
        UUID[] applications = new UUID[statuses.length];
        for (int i = 0; i < statuses.length; i++) {
            applications[i] = insertApplication(opportunities[i], artistId, statuses[i]);
        }
        UUID adminId = loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();

        mockMvc.perform(post(USERS + "/{userId}/role", artistId)
                        .cookie(adminCookie).with(withCsrf()).contentType("application/json")
                        .content("{\"role\":\"ORGANIZER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ORGANIZER"))
                .andExpect(jsonPath("$.organizerApproval").value("PENDING"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        for (int i = 0; i < statuses.length; i++) {
            String expected = i < 3 ? "WITHDRAWN" : statuses[i];
            assertThat(applicationStatus(applications[i])).isEqualTo(expected);
            if (i < 3) {
                var transition = jdbc.queryForMap("""
                        SELECT from_status, to_status, message, changed_by
                        FROM application_status_history WHERE application_id = ?
                        """, applications[i]);
                assertThat(transition).containsEntry("from_status", statuses[i])
                        .containsEntry("to_status", "WITHDRAWN")
                        .containsEntry("message", "Prijava je povučena zbog promjene uloge korisnika.")
                        .containsEntry("changed_by", null);
            }
        }
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM application_status_history
                WHERE application_id IN (?, ?, ?) AND to_status = 'WITHDRAWN'
                  AND changed_by IS NULL
                  AND message = 'Prijava je povučena zbog promjene uloge korisnika.'
                """, Integer.class, applications[0], applications[1], applications[2])).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM organizer_profiles WHERE user_id = ?",
                Integer.class, artistId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM artist_profiles WHERE user_id = ?",
                Integer.class, artistId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ADMIN");
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, artistId))
                .isEqualTo("ACTIVE");
        mockMvc.perform(get("/api/v1/me").cookie(artistCookie)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void odbijaIstuUloguPosljednjegAdministratoraNevaljaniStatusNepostojanjeINeadmina() throws Exception {
        UUID adminId = loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();
        UUID artistId = loginAs("ARTIST");
        Cookie artistCookie = sessionCookie();
        UUID blockedId = UUID.randomUUID();
        UUID invitedId = UUID.randomUUID();
        UUID missingId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, display_name, role, status) VALUES (?, 'Pozvani', 'ARTIST', 'INVITED')",
                invitedId);
        jdbc.update("""
                INSERT INTO users (id, display_name, email, role, status, updated_at)
                VALUES (?, 'Blokirani', 'blocked@example.test', 'ARTIST', 'BLOCKED', '2000-01-01T00:00:00Z')
                """, blockedId);

        changeRole(adminId, "ADMIN", adminCookie)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SAME_ROLE"));
        changeRole(adminId, "ARTIST", adminCookie)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("LAST_ADMIN"));
        changeRole(invitedId, "ORGANIZER", adminCookie)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        changeRole(missingId, "ARTIST", adminCookie)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        changeRole(adminId, "NOT_A_ROLE", adminCookie)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(post(USERS + "/{userId}/role", adminId).with(withCsrf())
                        .contentType("application/json").content("{\"role\":\"ARTIST\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        changeRole(artistId, "ORGANIZER", artistCookie)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        changeRole(blockedId, "ORGANIZER", adminCookie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.organizerApproval").value("PENDING"))
                .andExpect(jsonPath("$.organizationName").value(nullValue()));

        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ADMIN");
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, invitedId))
                .isEqualTo("ARTIST");
        assertThat(jdbc.queryForObject("SELECT updated_at FROM users WHERE id = ?", java.time.OffsetDateTime.class,
                blockedId)).isAfter(java.time.OffsetDateTime.parse("2000-01-01T00:00:00Z"));
    }

    @Test
    void administratorMozePromijenitiVlastituUloguAkoPostojiDrugiAktivniAdministrator() throws Exception {
        UUID adminId = loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();
        UUID otherAdminId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, display_name, email, role, status)
                VALUES (?, 'Drugi administrator', 'second-admin@example.test', 'ADMIN', 'ACTIVE')
                """, otherAdminId);

        changeRole(adminId, "ARTIST", adminCookie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ARTIST"));

        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ARTIST");
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, otherAdminId))
                .isEqualTo("ADMIN");
        mockMvc.perform(get("/api/v1/me").cookie(adminCookie)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @Test
    void promjenaUlogeUmjetnikaVracanjePovijestiNeuspjehaPonistavaCijeluTransakciju() throws Exception {
        UUID organizerId = loginAs("ORGANIZER");
        UUID opportunityId = insertOpportunity(organizerId, "PREPARATION");
        UUID artistId = loginAs("ARTIST");
        UUID applicationId = insertApplication(opportunityId, artistId, "SUBMITTED");
        UUID adminId = loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();
        jdbc.execute("""
                CREATE FUNCTION reject_role_change_history() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN RAISE EXCEPTION 'forced role-change history failure'; END;
                $$;
                CREATE TRIGGER reject_role_change_history BEFORE INSERT ON application_status_history
                FOR EACH ROW EXECUTE FUNCTION reject_role_change_history();
                """);

        try {
            mockMvc.perform(post(USERS + "/{userId}/role", artistId)
                            .cookie(adminCookie).with(withCsrf()).contentType("application/json")
                            .content("{\"role\":\"ORGANIZER\"}"))
                    .andExpect(status().isInternalServerError());
            assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, artistId))
                    .isEqualTo("ARTIST");
            assertThat(applicationStatus(applicationId)).isEqualTo("SUBMITTED");
            assertThat(jdbc.queryForObject("SELECT count(*) FROM organizer_profiles WHERE user_id = ?",
                    Integer.class, artistId)).isZero();
        } finally {
            jdbc.execute("DROP TRIGGER reject_role_change_history ON application_status_history");
            jdbc.execute("DROP FUNCTION reject_role_change_history()");
        }
    }

    private org.springframework.test.web.servlet.ResultActions changeRole(UUID userId, String role, Cookie cookie)
            throws Exception {
        return mockMvc.perform(post(USERS + "/{userId}/role", userId)
                .cookie(cookie).with(withCsrf()).contentType("application/json")
                .content("{\"role\":\"" + role + "\"}"));
    }

    private Cookie sessionCookie() {
        var jdbcSession = sessions.createSession();
        Session session = jdbcSession;
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(TestSecurityContextHolder.getContext().getAuthentication()));
        sessions.save(jdbcSession);
        TestSecurityContextHolder.clearContext();
        String cookieValue = Base64.getEncoder().encodeToString(session.getId().getBytes(StandardCharsets.UTF_8));
        return new Cookie("SESSION", cookieValue);
    }

    private UUID insertOpportunity(UUID organizerId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status)
                VALUES (?, ?, (SELECT id FROM opportunity_types LIMIT 1), 'Izložba', 'Opis', now() + interval '1 day',
                    'ONLINE', 'https://example.test', ?)
                """, id, organizerId, status);
        return id;
    }

    private UUID insertApplication(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }

    private String opportunityStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, id);
    }

    private String applicationStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, id);
    }
}
