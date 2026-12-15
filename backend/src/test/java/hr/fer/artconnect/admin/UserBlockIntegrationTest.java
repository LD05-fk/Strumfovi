package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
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
import org.springframework.test.web.servlet.ResultActions;

class UserBlockIntegrationTest extends IntegrationTestBase {
    private static final String USERS = "/api/v1/admin/users";
    private static final OffsetDateTime INITIAL_UPDATE = OffsetDateTime.parse("2000-01-01T10:00:00Z");

    @Autowired JdbcTemplate jdbc;
    @Autowired JdbcIndexedSessionRepository sessions;

    @Test
    void blokiranjeZatvaraPrilikeIOdbijaStariKolacicAOdblokiranjeNeOtvaraPrilike() throws Exception {
        UUID organizerId = loginAs("ORGANIZER");
        Cookie organizerCookie = sessionCookie();
        jdbc.update("INSERT INTO organizer_profiles (user_id, organization_name) VALUES (?, ?)",
                organizerId, "Testna galerija");
        UUID firstOpen = insertOpportunity(organizerId, "OPEN");
        UUID secondOpen = insertOpportunity(organizerId, "OPEN");
        UUID draft = insertOpportunity(organizerId, "PREPARATION");
        UUID otherOpen = insertOpportunity(loginAs("ORGANIZER"), "OPEN");
        loginAs("ADMIN");
        Cookie adminCookie = sessionCookie();
        jdbc.update("UPDATE users SET updated_at = ? WHERE id = ?", INITIAL_UPDATE, organizerId);

        // Isti kolačić radi prije blokade, tako da kasniji 403 provjerava stvarnu promjenu statusa.
        mockMvc.perform(get("/api/v1/me").cookie(organizerCookie)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(organizerId.toString()));

        changeStatus(organizerId, "block", adminCookie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.*", hasSize(9)))
                .andExpect(jsonPath("$.id").value(organizerId.toString()))
                .andExpect(jsonPath("$.role").value("ORGANIZER"))
                .andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.organizationName").value("Testna galerija"));
        assertThat(jdbc.queryForObject("SELECT blocked_at FROM users WHERE id = ?", OffsetDateTime.class, organizerId))
                .isNotNull();
        assertThat(jdbc.queryForObject("SELECT updated_at FROM users WHERE id = ?", OffsetDateTime.class, organizerId))
                .isAfter(INITIAL_UPDATE);
        assertThat(opportunityStatus(firstOpen)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(secondOpen)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(draft)).isEqualTo("PREPARATION");
        assertThat(opportunityStatus(otherOpen)).isEqualTo("OPEN");

        mockMvc.perform(get("/api/v1/me").cookie(organizerCookie)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));
        mockMvc.perform(get("/api/v1/me").cookie(organizerCookie)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        changeStatus(organizerId, "unblock", adminCookie)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        assertThat(jdbc.queryForObject("SELECT blocked_at FROM users WHERE id = ?", OffsetDateTime.class, organizerId))
                .isNull();
        assertThat(opportunityStatus(firstOpen)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(secondOpen)).isEqualTo("CLOSED");
    }

    @Test
    void vracaKorisnikaBezUlogeNaOnboardingIOdbijaPonavljanjeAkcije() throws Exception {
        UUID userId = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, display_name, status) VALUES (?, ?, 'ONBOARDING')",
                userId, "Novi korisnik");
        loginAs("ADMIN");
        Cookie admin = sessionCookie();

        changeStatus(userId, "block", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
        changeStatus(userId, "block", admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
        changeStatus(userId, "unblock", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ONBOARDING"))
                .andExpect(jsonPath("$.role").value(nullValue()));
        changeStatus(userId, "unblock", admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void objeRuteProvjeravajuPristupIPostojanjeRacunaAAdminNeMozeBlokiratiSebe() throws Exception {
        UUID adminId = loginAs("ADMIN");
        Cookie admin = sessionCookie();
        UUID artistId = loginAs("ARTIST");
        Cookie artist = sessionCookie();
        UUID missingId = UUID.randomUUID();

        for (String action : new String[]{"block", "unblock"}) {
            mockMvc.perform(post(USERS + "/{userId}/{action}", artistId, action).with(withCsrf()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
            changeStatus(artistId, action, artist).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
            changeStatus(missingId, action, admin).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }

        mockMvc.perform(post(USERS + "/{userId}/block", artistId).cookie(admin))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        changeStatus(adminId, "block", admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CANNOT_BLOCK_SELF"));
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ACTIVE");
    }

    private ResultActions changeStatus(UUID userId, String action, Cookie cookie) throws Exception {
        return mockMvc.perform(post(USERS + "/{userId}/{action}", userId, action).cookie(cookie).with(withCsrf()));
    }

    private Cookie sessionCookie() {
        var jdbcSession = sessions.createSession();
        Session session = jdbcSession;
        // Spremamo prijavu u istu tablicu kao aplikacija. HTTP pozivi je šalju samo preko kolačića.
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

    private String opportunityStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, id);
    }
}
