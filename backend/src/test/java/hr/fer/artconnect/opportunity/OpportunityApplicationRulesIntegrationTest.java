package hr.fer.artconnect.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;

/** Pravila prilike koja ovise o prijavama: zaštita brisanja i vidljivost arhivirane prilike (OPP-04). */
class OpportunityApplicationRulesIntegrationTest extends IntegrationTestBase {
    private static final String PATH = "/api/v1/opportunities/";

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    @Test
    void prilikaSPovucenomPrijavomSeNeBriseABezPrijavaSeBrise() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID application = application(opportunity, user("ARTIST"), "WITHDRAWN");

        mockMvc.perform(delete(PATH + opportunity).with(withCsrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("HAS_APPLICATIONS"))
                .andExpect(jsonPath("$.error.message").value(
                        "Prilika ima prijave pa se ne može obrisati. Možete je arhivirati."));
        assertThat(count("opportunities", opportunity)).isEqualTo(1);
        assertThat(count("applications", application)).isEqualTo(1);

        jdbc.update("DELETE FROM applications WHERE id = ?", application);
        mockMvc.perform(delete(PATH + opportunity).with(withCsrf()))
                .andExpect(status().isNoContent());
        assertThat(count("opportunities", opportunity)).isZero();
    }

    @Test
    void arhiviranuPrilikuVidiSamoUmjetnikKojiImaPrijavu() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "CLOSED", true);
        UUID applicant = user("ARTIST");
        application(opportunity, applicant, "SUBMITTED");

        loginAsExisting(applicant);
        mockMvc.perform(get(PATH + opportunity))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(opportunity.toString()))
                .andExpect(jsonPath("$.archived").value(true));
        // Zahtjevi prijave dijele isto pravilo vidljivosti.
        mockMvc.perform(get(PATH + opportunity + "/requirements"))
                .andExpect(status().isOk());

        loginAs("ARTIST");
        mockMvc.perform(get(PATH + opportunity))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        mockMvc.perform(get(PATH + opportunity).with(anonymous()))
                .andExpect(status().isNotFound());
    }

    @Test
    void arhiviranaSkrivenaPrilikaOstajeNevidljivaIUmjetnikuSPrijavom() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"), "CLOSED", true);
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true WHERE id = ?", opportunity);
        UUID applicant = user("ARTIST");
        application(opportunity, applicant, "WITHDRAWN");

        loginAsExisting(applicant);
        mockMvc.perform(get(PATH + opportunity))
                .andExpect(status().isNotFound());
    }

    private UUID opportunity(UUID organizerId, String status, boolean archived) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (
                    id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, archived
                ) VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days',
                    'ONLINE', 'https://example.org', ?, ?)
                """, id, organizerId, typeId, status, archived);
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

    private void loginAsExisting(UUID id) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(id).orElseThrow()));
    }

    private int count(String table, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id = ?", Integer.class, id);
    }
}
