package hr.fer.artconnect.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.file.service.FileStorageService;
import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

class AccountDeletionIntegrationTest extends IntegrationTestBase {
    @TempDir
    Path storageRoot;

    @Autowired JdbcTemplate jdbc;
    @Autowired JdbcIndexedSessionRepository sessions;
    @Autowired FileStorageService fileStorage;
    @Autowired ArtConnectOidcUserService oidcUserService;

    private Object originalRoot;

    // FileStorageService dijele svi integracijski testovi, pa se korijen nakon testa vraća.
    @BeforeEach
    void useTemporaryStorage() {
        originalRoot = ReflectionTestUtils.getField(fileStorage, "root");
        ReflectionTestUtils.setField(fileStorage, "root", storageRoot.toAbsolutePath().normalize());
    }

    @AfterEach
    void restoreStorage() {
        ReflectionTestUtils.setField(fileStorage, "root", originalRoot);
    }

    @Test
    void umjetnikuBriseSadrzajIDatotekeAPrijavaOstaje() throws Exception {
        UUID opportunityId = insertOpportunity(loginAs("ORGANIZER"), "CLOSED");
        UUID artistId = loginAs("ARTIST");
        Cookie session = sessionCookie();
        jdbc.update("INSERT INTO artist_profiles (user_id, biography) VALUES (?, 'Biografija')", artistId);
        jdbc.update("""
                INSERT INTO past_exhibitions (id, artist_id, title, year, place)
                VALUES (?, ?, 'Izložba', 2020, 'Zagreb')
                """, UUID.randomUUID(), artistId);
        jdbc.update("INSERT INTO participations (id, opportunity_id, artist_id) VALUES (?, ?, ?)",
                UUID.randomUUID(), opportunityId, artistId);
        UUID artworkId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility)
                VALUES (?, ?, 'Djelo', 2024, 'Ulje', 'PUBLIC')
                """, artworkId, artistId);
        UUID imageFileId = insertFile(artistId, "ARTWORK_IMAGE");
        jdbc.update("""
                INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text)
                VALUES (?, ?, ?, 0, 'Slika')
                """, UUID.randomUUID(), artworkId, imageFileId);
        UUID attachmentId = insertFile(artistId, "APPLICATION_ATTACHMENT");
        UUID applicationId = insertApplication(opportunityId, artistId, attachmentId, artworkId);

        deleteAccount(session).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(count("artist_profiles", "user_id", artistId)).isZero();
        assertThat(count("past_exhibitions", "artist_id", artistId)).isZero();
        assertThat(count("participations", "artist_id", artistId)).isZero();
        assertThat(count("artworks", "artist_id", artistId)).isZero();
        assertThat(count("artwork_images", "artwork_id", artworkId)).isZero();
        assertThat(count("stored_files", "owner_id", artistId)).isZero();
        assertThat(storageRoot.resolve(imageFileId.toString())).doesNotExist();
        assertThat(storageRoot.resolve(attachmentId.toString())).doesNotExist();

        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, applicationId))
                .isEqualTo("SUBMITTED");
        assertThat(jdbc.queryForList("SELECT file_id, artwork_id FROM application_items WHERE application_id = ?",
                applicationId)).hasSize(2).allSatisfy(item -> assertThat(item.values()).containsOnlyNulls());
        assertThat(jdbc.queryForMap("SELECT * FROM users WHERE id = ?", artistId))
                .containsEntry("display_name", "Obrisani korisnik")
                .containsEntry("email", null)
                .containsEntry("google_sub", null)
                .containsEntry("avatar_url", null)
                .containsEntry("role", "ARTIST")
                .containsEntry("status", "DELETED")
                .hasEntrySatisfying("deleted_at", deletedAt -> assertThat(deletedAt).isNotNull());
    }

    @Test
    void organizatoruZatvaraOtvorenePrilikeIBriseProfil() throws Exception {
        UUID organizerId = loginAs("ORGANIZER");
        Cookie session = sessionCookie();
        jdbc.update("INSERT INTO organizer_profiles (user_id, organization_name) VALUES (?, 'Galerija')", organizerId);
        UUID open = insertOpportunity(organizerId, "OPEN");
        UUID preparation = insertOpportunity(organizerId, "PREPARATION");

        deleteAccount(session).andExpect(status().isNoContent());

        assertThat(opportunityStatus(open)).isEqualTo("CLOSED");
        assertThat(opportunityStatus(preparation)).isEqualTo("PREPARATION");
        assertThat(count("organizer_profiles", "user_id", organizerId)).isZero();
        mockMvc.perform(get("/api/v1/opportunities/{id}", open))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizer.displayName").value("Obrisani korisnik"));
    }

    @Test
    void ponistavaSesijeAPonovnaPrijavaStvaraNoviRacun() throws Exception {
        UUID userId = loginAs("ARTIST");
        jdbc.update("UPDATE users SET google_sub = 'google-sub', email = 'ana@example.test' WHERE id = ?", userId);
        var authentication = TestSecurityContextHolder.getContext().getAuthentication();
        Cookie session = sessionCookie();
        TestSecurityContextHolder.setAuthentication(authentication);
        Cookie otherSession = sessionCookie();

        deleteAccount(session).andExpect(status().isNoContent()).andExpect(cookie().maxAge("SESSION", 0));

        // Trenutna sesija je obrisana odmah, a drugu odbija filter pri sljedećem zahtjevu.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class)).isEqualTo(1);
        for (Cookie oldSession : List.of(session, otherSession)) {
            mockMvc.perform(get("/api/v1/me").cookie(oldSession))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        }

        Instant now = Instant.now();
        var idToken = OidcIdToken.withTokenValue("test-id-token").subject("google-sub").issuedAt(now)
                .expiresAt(now.plusSeconds(3600)).claim("email", "ana@example.test")
                .claim("email_verified", true).claim("name", "Ana").build();
        var principal = oidcUserService.processOidcUser(new DefaultOidcUser(List.of(), idToken));
        assertThat(principal.getUserId()).isNotEqualTo(userId);
        assertThat(principal.getStatus()).isEqualTo(UserStatus.ONBOARDING);
    }

    @Test
    void onboardingKorisnikMozeObrisatiRacun() throws Exception {
        loginOnboarding();
        deleteAccount(sessionCookie()).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT status FROM users", String.class)).isEqualTo("DELETED");
    }

    @Test
    void bezIspravnePotvrdeIliPrijaveRacunOstaje() throws Exception {
        UUID userId = loginAs("ARTIST");
        Cookie session = sessionCookie();

        mockMvc.perform(delete("/api/v1/me").cookie(session).with(withCsrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("X-Confirm-Delete"));
        mockMvc.perform(delete("/api/v1/me").cookie(session).with(withCsrf()).header("X-Confirm-Delete", "obrisi"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mockMvc.perform(delete("/api/v1/me").with(withCsrf()).header("X-Confirm-Delete", "OBRISI"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        assertThat(userStatus(userId)).isEqualTo("ACTIVE");
    }

    @Test
    void jediniAktivniAdministratorNeMozeObrisatiRacun() throws Exception {
        UUID adminId = loginAs("ADMIN");
        Cookie session = sessionCookie();

        deleteAccount(session).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("LAST_ADMIN"));
        assertThat(userStatus(adminId)).isEqualTo("ACTIVE");

        loginAs("ADMIN");
        TestSecurityContextHolder.clearContext();
        deleteAccount(session).andExpect(status().isNoContent());
        assertThat(userStatus(adminId)).isEqualTo("DELETED");
    }

    private ResultActions deleteAccount(Cookie session) throws Exception {
        return mockMvc.perform(delete("/api/v1/me").cookie(session).with(withCsrf())
                .header("X-Confirm-Delete", "OBRISI"));
    }

    private Cookie sessionCookie() {
        var jdbcSession = sessions.createSession();
        Session session = jdbcSession;
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(TestSecurityContextHolder.getContext().getAuthentication()));
        sessions.save(jdbcSession);
        TestSecurityContextHolder.clearContext();
        return new Cookie("SESSION",
                Base64.getEncoder().encodeToString(session.getId().getBytes(StandardCharsets.UTF_8)));
    }

    private UUID insertFile(UUID ownerId, String purpose) throws Exception {
        UUID id = UUID.randomUUID();
        Files.write(storageRoot.resolve(id.toString()), new byte[] {1});
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, ?, 'slika.jpg', 'image/jpeg', 1, ?)
                """, id, ownerId, purpose, id.toString());
        return id;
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

    private UUID insertApplication(UUID opportunityId, UUID artistId, UUID fileId, UUID artworkId) {
        UUID requirementId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count)
                VALUES (?, ?, 'Prilozi', 'IMAGES', 5)
                """, requirementId, opportunityId);
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, 'SUBMITTED')",
                id, opportunityId, artistId);
        String insertItem = "INSERT INTO application_items (id, application_id, requirement_id, %s) VALUES (?, ?, ?, ?)";
        jdbc.update(insertItem.formatted("file_id"), UUID.randomUUID(), id, requirementId, fileId);
        jdbc.update(insertItem.formatted("artwork_id"), UUID.randomUUID(), id, requirementId, artworkId);
        return id;
    }

    private int count(String table, String column, UUID id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, id);
    }

    private String opportunityStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, id);
    }

    private String userStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id);
    }
}
