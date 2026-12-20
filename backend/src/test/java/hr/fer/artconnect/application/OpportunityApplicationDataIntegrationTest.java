package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;

/** applicationCounts u GET /me/opportunities i myApplicationId u GET /opportunities/{id}. */
class OpportunityApplicationDataIntegrationTest extends IntegrationTestBase {
    private static final String[] COUNTED = {"SUBMITTED", "UNDER_REVIEW", "UNDER_REVIEW", "NEEDS_INFO",
            "ACCEPTED", "ACCEPTED", "ACCEPTED", "REJECTED"};

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired EntityManagerFactory entityManagerFactory;

    @Test
    void organizatorDobivaStvarneBrojeveBezPovucenih() throws Exception {
        UUID organizer = loginAs("ORGANIZER");
        UUID withApplications = opportunity(organizer);
        UUID empty = opportunity(organizer);
        jdbc.update("UPDATE opportunities SET created_at = now() - interval '1 day' WHERE id = ?", empty);
        for (String status : COUNTED) {
            application(withApplications, user("ARTIST"), status);
        }
        application(withApplications, user("ARTIST"), "WITHDRAWN");

        mockMvc.perform(get("/api/v1/me/opportunities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(withApplications.toString()))
                .andExpect(jsonPath("$.data[0].applicationCounts.total").value(8))
                .andExpect(jsonPath("$.data[0].applicationCounts.submitted").value(1))
                .andExpect(jsonPath("$.data[0].applicationCounts.underReview").value(2))
                .andExpect(jsonPath("$.data[0].applicationCounts.needsInfo").value(1))
                .andExpect(jsonPath("$.data[0].applicationCounts.accepted").value(3))
                .andExpect(jsonPath("$.data[0].applicationCounts.rejected").value(1))
                .andExpect(jsonPath("$.data[1].id").value(empty.toString()))
                .andExpect(jsonPath("$.data[1].applicationCounts.total").value(0));
    }

    @Test
    void brojUpitaNeOvisiOBrojuPrilikaNaStranici() throws Exception {
        UUID organizer = loginAs("ORGANIZER");
        UUID first = opportunity(organizer);
        application(first, user("ARTIST"), "SUBMITTED");
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            mockMvc.perform(get("/api/v1/me/opportunities")).andExpect(jsonPath("$.data.length()").value(1));
            long onePage = statistics.getPrepareStatementCount();

            for (int i = 0; i < 3; i++) {
                application(opportunity(organizer), user("ARTIST"), "ACCEPTED");
            }
            statistics.clear();
            mockMvc.perform(get("/api/v1/me/opportunities")).andExpect(jsonPath("$.data.length()").value(4));

            assertThat(statistics.getPrepareStatementCount()).isEqualTo(onePage);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void umjetnikVidiIdSvojeAktivnePrijave() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"));
        UUID artist = loginAs("ARTIST");
        application(opportunity, artist, "WITHDRAWN");
        UUID active = application(opportunity, artist, "NEEDS_INFO");
        application(opportunity, user("ARTIST"), "SUBMITTED");

        mockMvc.perform(get(path(opportunity)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myApplicationId").value(active.toString()));
    }

    @Test
    void myApplicationIdJeNullBezAktivnePrijaveZaDrugeUlogeINeprijavljene() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer);
        UUID artist = loginAs("ARTIST");
        application(opportunity, artist, "WITHDRAWN");

        mockMvc.perform(get(path(opportunity)))
                .andExpect(jsonPath("$.myApplicationId").value(nullValue()));

        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(organizer).orElseThrow()));
        mockMvc.perform(get(path(opportunity)))
                .andExpect(jsonPath("$.myApplicationId").value(nullValue()));

        mockMvc.perform(get(path(opportunity)).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myApplicationId").value(nullValue()));
    }

    private static String path(UUID opportunityId) {
        return "/api/v1/opportunities/" + opportunityId;
    }

    private UUID opportunity(UUID organizerId) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days', 'ONLINE', 'https://example.org', 'OPEN')
                """, id, organizerId, typeId);
        return id;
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
