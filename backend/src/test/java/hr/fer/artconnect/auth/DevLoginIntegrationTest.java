package hr.fer.artconnect.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.servlet.http.Cookie;

@Import(DevLoginIntegrationTest.TestController.class)
@ActiveProfiles("dev")
class DevLoginIntegrationTest extends IntegrationTestBase {
    private static final String LOGIN_PATH = "/api/v1/dev/login-as";

    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    FindByIndexNameSessionRepository<?> sessions;

    @Test
    void blokiranjePonistavaSvakuSesijuPriNjezinomSljedecemZahtjevu() throws Exception {
        String email = "blokirani@artconnect.test";
        UUID userId = addUser(email, "ARTIST", "ACTIVE");
        Cookie[] logins = {login(email), login(email)};

        jdbcTemplate.update("UPDATE users SET status = 'BLOCKED' WHERE id = ?", userId);

        // Druga sesija mora dobiti vlastiti 403 kad prvi put pošalje zahtjev.
        for (Cookie session : logins) {
            mockMvc.perform(get("/api/v1/me").cookie(session))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"))
                    .andExpect(jsonPath("$.error.message").value("Vaš račun je blokiran."));
        }
        assertThat(sessions.findByPrincipalName(userId.toString())).isEmpty();
    }

    @Test
    void promjenaUlogeIBrisanjeRacunaPonistavajuSesiju() throws Exception {
        String email = "stara-sesija@artconnect.test";
        UUID userId = addUser(email, "ARTIST", "ACTIVE");
        Cookie artistSession = login(email);

        jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", userId);
        expectInvalidSession(userId, artistSession);
        Cookie adminSession = login(email);
        mockMvc.perform(get("/api/v1/me").cookie(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        jdbcTemplate.update("UPDATE users SET status = 'DELETED' WHERE id = ?", userId);
        expectInvalidSession(userId, adminSession);
    }

    @Test
    void prijavaPostavljaPrincipalUSesijuINormaliziraEmail() throws Exception {
        UUID userId = addUser("umjetnik@artconnect.test", "ARTIST", "ACTIVE");
        Cookie oldSession = createSession();

        MvcResult result = mockMvc.perform(post(LOGIN_PATH)
                        .cookie(oldSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"UMJETNIK@ARTCONNECT.TEST"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.displayName").value("Test korisnik"))
                .andExpect(jsonPath("$.email").value("umjetnik@artconnect.test"))
                .andExpect(jsonPath("$.role").value("ARTIST"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        Cookie newSession = result.getResponse().getCookie("SESSION");
        assertThat(newSession).isNotNull();
        assertThat(newSession.getValue()).isNotEqualTo(oldSession.getValue());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_login_at IS NOT NULL FROM users WHERE id = ?", Boolean.class, userId))
                .isTrue();

        mockMvc.perform(get("/api/v1/me").cookie(newSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.displayName").value("Test korisnik"))
                .andExpect(jsonPath("$.email").value("umjetnik@artconnect.test"))
                .andExpect(jsonPath("$.role").value("ARTIST"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void prijavaAktiviraPozvanogKorisnikaBezGoogleSuba() throws Exception {
        UUID userId = addUser("pozvani@artconnect.test", "ADMIN", "INVITED");

        mockMvc.perform(post(LOGIN_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"pozvani@artconnect.test"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM users WHERE id = ?", String.class, userId)).isEqualTo("ACTIVE");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT google_sub FROM users WHERE id = ?", String.class, userId)).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_login_at IS NOT NULL FROM users WHERE id = ?", Boolean.class, userId))
                .isTrue();
    }

    @Test
    void resetUserVracaDevKorisnikaUOnboarding() throws Exception {
        UUID userId = addUser("novi@artconnect.test", "ARTIST", "ACTIVE");
        jdbcTemplate.update(
                "INSERT INTO organizer_profiles (user_id, organization_name, updated_at) "
                        + "VALUES (?, ?, CURRENT_TIMESTAMP)",
                userId, "Privremeni naziv");

        mockMvc.perform(post("/api/v1/dev/reset-user"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novi@artconnect.test"))
                .andExpect(jsonPath("$.role").value(nullValue()))
                .andExpect(jsonPath("$.status").value("ONBOARDING"))
                .andExpect(jsonPath("$.organizerApproval").value(nullValue()));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT role FROM users WHERE id = ?", String.class, userId)).isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM users WHERE id = ?", String.class, userId))
                .isEqualTo("ONBOARDING");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT organizer_approval FROM users WHERE id = ?", String.class, userId))
                .isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM organizer_profiles WHERE user_id = ?",
                Long.class, userId))
                .isZero();
    }

    @Test
    void neispravanEmailVracaValidacijskuGresku() throws Exception {
        String emailOverLimit = "a".repeat(64) + "@"
                + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(62);
        assertThat(emailOverLimit).hasSize(255);

        for (String body : new String[] {
                "{}",
                """
                {"email":""}
                """,
                """
                {"email":"nije-email"}
                """,
                "{\"email\":\"" + emailOverLimit + "\"}"
        }) {
            mockMvc.perform(post(LOGIN_PATH)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void nepostojeciIObrisaniKorisnikVracajuNotFound() throws Exception {
        UUID deletedId = addUser("obrisani@artconnect.test", "ARTIST", "DELETED");

        for (String email : new String[] {"nepostojeci@artconnect.test", "obrisani@artconnect.test"}) {
            mockMvc.perform(post(LOGIN_PATH)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM users WHERE id = ?", String.class, deletedId)).isEqualTo("DELETED");
        String emailAtLimit = "a".repeat(64) + "@"
                + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(61);
        assertThat(emailAtLimit).hasSize(254);
        mockMvc.perform(post(LOGIN_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + emailAtLimit + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    private Cookie login(String email) throws Exception {
        Cookie cookie = mockMvc.perform(post(LOGIN_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private void expectInvalidSession(UUID userId, Cookie oldSession) throws Exception {
        mockMvc.perform(get("/api/v1/me").cookie(oldSession))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        // Sam 401 ne pokazuje je li sesija stvarno uklonjena iz baze.
        assertThat(sessions.findByPrincipalName(userId.toString())).isEmpty();
    }

    private UUID addUser(String email, String role, String status) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO users (id, email, display_name, role, status, organizer_approval) "
                        + "VALUES (?, ?, 'Test korisnik', ?, ?, ?)",
                id, email, role, status, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private Cookie createSession() throws Exception {
        return mockMvc.perform(get("/api/v1/dev/test/session"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("SESSION");
    }

    @RestController
    public static class TestController {
        @GetMapping("/api/v1/dev/test/session")
        public String createSession(jakarta.servlet.http.HttpSession session) {
            session.setAttribute("test", "value");
            return "OK";
        }
    }
}
