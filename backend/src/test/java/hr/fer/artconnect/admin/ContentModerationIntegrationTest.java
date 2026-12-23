package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.file.service.FileStorageProperties;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * ADM-03-BE12: administrator skriva i vraća priliku i djelo. Što tko vidi dok je sadržaj skriven
 * detaljno pokriva {@link ContentVisibilityIntegrationTest}; ovdje se provjerava tok kroz
 * administratorske rute i da se mijenja samo zastavica skrivanja.
 */
class ContentModerationIntegrationTest extends IntegrationTestBase {
    private static final OffsetDateTime INITIAL_UPDATE = OffsetDateTime.parse("2000-01-01T10:00:00Z");
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x01};

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    // Korijen pohrane zajedničkog testnog konteksta, kao u ContentVisibilityIntegrationTest.
    @Autowired FileStorageProperties storage;

    private final List<Path> writtenFiles = new ArrayList<>();

    private UUID organizer;
    private UUID artist;
    private UUID admin;

    @BeforeEach
    void users() {
        organizer = user("ORGANIZER");
        artist = user("ARTIST");
        admin = user("ADMIN");
    }

    @AfterEach
    void deleteWrittenFiles() throws IOException {
        for (Path file : writtenFiles) {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void skrivenaPrilikaNestajeIzPretrageVlasnikJeVidiAVracanjemJePonovnoJavna() throws Exception {
        UUID opportunity = opportunity();
        UUID application = application(opportunity);
        jdbc.update("UPDATE opportunities SET updated_at = ? WHERE id = ?", INITIAL_UPDATE, opportunity);
        expectPublicOpportunities(1);

        moderate("opportunities", opportunity, "hide").andExpect(status().isNoContent())
                .andExpect(content().string(""));
        expectPublicOpportunities(0);
        mockMvc.perform(get("/api/v1/me/opportunities").with(as(organizer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].id").value(opportunity.toString()))
                .andExpect(jsonPath("$.data[0].hiddenByAdmin").value(true))
                .andExpect(jsonPath("$.data[0].status").value("OPEN"))
                .andExpect(jsonPath("$.data[0].applicationCounts.total").value(1));
        Map<String, Object> hidden = opportunityRow(opportunity);
        assertThat(hidden.get("hidden_by_admin")).isEqualTo(true);
        assertThat(hidden.get("hidden_at")).isNotNull();
        assertThat(jdbc.queryForObject("SELECT updated_at FROM opportunities WHERE id = ?", OffsetDateTime.class,
                opportunity)).isAfter(INITIAL_UPDATE);
        assertThat(hidden.get("status")).isEqualTo("OPEN");
        assertThat(applicationStatus(application)).isEqualTo("SUBMITTED");

        // Ponovljeno skrivanje ne prepisuje vrijeme skrivanja ni zadnje izmjene.
        moderate("opportunities", opportunity, "hide").andExpect(status().isNoContent());
        assertThat(opportunityRow(opportunity)).isEqualTo(hidden);

        moderate("opportunities", opportunity, "restore").andExpect(status().isNoContent())
                .andExpect(content().string(""));
        expectPublicOpportunities(1);
        mockMvc.perform(get("/api/v1/opportunities/{id}", opportunity).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hiddenByAdmin").value(false));
        Map<String, Object> restored = opportunityRow(opportunity);
        assertThat(restored.get("hidden_by_admin")).isEqualTo(false);
        assertThat(restored.get("hidden_at")).isNull();
        assertThat(restored.get("status")).isEqualTo("OPEN");
        assertThat(applicationStatus(application)).isEqualTo("SUBMITTED");

        moderate("opportunities", opportunity, "restore").andExpect(status().isNoContent());
        assertThat(opportunityRow(opportunity)).isEqualTo(restored);
    }

    @Test
    void skrivenoDjeloISlikaNestajuZaPosjetiteljaAVracanjemDjeloZadrzavaVidljivost() throws Exception {
        UUID artwork = artwork("PUBLIC");
        UUID image = image(artwork);
        UUID privateArtwork = artwork("PRIVATE");

        moderate("artworks", artwork, "hide").andExpect(status().isNoContent())
                .andExpect(content().string(""));
        moderate("artworks", privateArtwork, "hide").andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/artists/{id}/artworks", artist).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(0));
        mockMvc.perform(get("/api/v1/artworks/{id}", artwork).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/v1/files/{id}", image).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        mockMvc.perform(get("/api/v1/artworks/{id}", artwork).with(as(artist)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hiddenByAdmin").value(true))
                .andExpect(jsonPath("$.visibility").value("PUBLIC"));
        mockMvc.perform(get("/api/v1/files/{id}", image).with(as(artist))).andExpect(status().isOk());
        assertThat(artworkRow(artwork)).containsEntry("hidden_by_admin", true).containsEntry("visibility", "PUBLIC");
        assertThat(artworkRow(artwork).get("hidden_at")).isNotNull();

        moderate("artworks", artwork, "restore").andExpect(status().isNoContent())
                .andExpect(content().string(""));
        moderate("artworks", privateArtwork, "restore").andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/artists/{id}/artworks", artist).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].id").value(artwork.toString()))
                .andExpect(jsonPath("$.data[0].hiddenByAdmin").value(false));
        mockMvc.perform(get("/api/v1/files/{id}", image).with(anonymous())).andExpect(status().isOk());
        assertThat(artworkRow(artwork)).containsEntry("hidden_by_admin", false).containsEntry("visibility", "PUBLIC");
        assertThat(artworkRow(artwork).get("hidden_at")).isNull();
        // Privatno djelo nakon vraćanja ostaje privatno i posjetitelj ga i dalje ne vidi.
        assertThat(artworkRow(privateArtwork)).containsEntry("hidden_by_admin", false)
                .containsEntry("visibility", "PRIVATE");
    }

    @Test
    void neAdministratorDobivaForbiddenANepostojeciSadrzajNotFound() throws Exception {
        UUID opportunity = opportunity();
        UUID artwork = artwork("PUBLIC");
        Map<String, UUID> existing = Map.of("opportunities", opportunity, "artworks", artwork);

        for (var target : existing.entrySet()) {
            for (String action : List.of("hide", "restore")) {
                for (UUID caller : List.of(organizer, artist)) {
                    mockMvc.perform(post("/api/v1/admin/{type}/{id}/{action}", target.getKey(), target.getValue(),
                                    action).with(as(caller)).with(withCsrf()))
                            .andExpect(status().isForbidden())
                            .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
                }
                mockMvc.perform(post("/api/v1/admin/{type}/{id}/{action}", target.getKey(), target.getValue(),
                                action).with(anonymous()).with(withCsrf()))
                        .andExpect(status().isUnauthorized())
                        .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
                moderate(target.getKey(), UUID.randomUUID(), action)
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
            }
        }
        assertThat(opportunityRow(opportunity).get("hidden_by_admin")).isEqualTo(false);
        assertThat(artworkRow(artwork).get("hidden_by_admin")).isEqualTo(false);
    }

    @Test
    void skriveniSadrzajFiltriraTipStraniciMjesovitiSkupISortiraPoVremenuSkrivanja() throws Exception {
        UUID olderOpportunity = opportunity();
        UUID newerOpportunity = opportunity();
        UUID olderArtwork = artwork("PRIVATE");
        UUID newerArtwork = artwork("PUBLIC");
        OffsetDateTime older = OffsetDateTime.parse("2026-10-01T10:00:00Z");
        OffsetDateTime artworkTime = OffsetDateTime.parse("2026-10-02T10:00:00Z");
        OffsetDateTime newer = OffsetDateTime.parse("2026-10-03T10:00:00Z");
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true, hidden_at = ? WHERE id = ?",
                older, olderOpportunity);
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true, hidden_at = ? WHERE id = ?",
                newer, newerOpportunity);
        jdbc.update("UPDATE artworks SET hidden_by_admin = true, hidden_at = ? WHERE id = ?",
                older, olderArtwork);
        jdbc.update("UPDATE artworks SET hidden_by_admin = true, hidden_at = ? WHERE id = ?",
                artworkTime, newerArtwork);

        mockMvc.perform(get("/api/v1/admin/hidden-content").with(as(admin)).param("pageSize", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].id").value(newerOpportunity.toString()))
                .andExpect(jsonPath("$.data[0].type").value("OPPORTUNITY"))
                .andExpect(jsonPath("$.data[0].owner.id").value(organizer.toString()))
                .andExpect(jsonPath("$.data[0].owner.displayName").value("Test korisnik"))
                .andExpect(jsonPath("$.data[1].id").value(newerArtwork.toString()))
                .andExpect(jsonPath("$.data[1].type").value("ARTWORK"))
                .andExpect(jsonPath("$.data[1].owner.id").value(artist.toString()))
                .andExpect(jsonPath("$.data[2].id").value(olderArtwork.toString()))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.pageSize").value(3))
                .andExpect(jsonPath("$.meta.total").value(4));

        mockMvc.perform(get("/api/v1/admin/hidden-content").with(as(admin))
                        .param("type", "OPPORTUNITY").param("page", "2").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(olderOpportunity.toString()))
                .andExpect(jsonPath("$.data[0].type").value("OPPORTUNITY"))
                .andExpect(jsonPath("$.meta.page").value(2))
                .andExpect(jsonPath("$.meta.pageSize").value(1))
                .andExpect(jsonPath("$.meta.total").value(2));

        mockMvc.perform(get("/api/v1/admin/hidden-content").with(as(admin))
                        .param("type", "ARTWORK").param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(newerArtwork.toString()))
                .andExpect(jsonPath("$.data[0].type").value("ARTWORK"))
                .andExpect(jsonPath("$.meta.total").value(2));
    }

    @Test
    void popisSkrivenogSadrzajaValidiraTipIZahtijevaAdministratora() throws Exception {
        mockMvc.perform(get("/api/v1/admin/hidden-content").with(as(organizer)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/v1/admin/hidden-content").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/admin/hidden-content").with(as(admin)).param("type", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("type"));
    }

    private ResultActions moderate(String type, UUID id, String action) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/{type}/{id}/{action}", type, id, action)
                .with(as(admin)).with(withCsrf()));
    }

    private void expectPublicOpportunities(int total) throws Exception {
        mockMvc.perform(get("/api/v1/opportunities").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(total));
    }

    // Korisnik se čita iz baze pri svakom zahtjevu, kao kod stvarne sesije.
    private RequestPostProcessor as(UUID userId) {
        return authentication(TestPrincipals.authentication(users.findById(userId).orElseThrow()));
    }

    private Map<String, Object> opportunityRow(UUID id) {
        return jdbc.queryForMap(
                "SELECT status, hidden_by_admin, hidden_at, updated_at FROM opportunities WHERE id = ?", id);
    }

    private Map<String, Object> artworkRow(UUID id) {
        return jdbc.queryForMap("SELECT visibility, hidden_by_admin, hidden_at FROM artworks WHERE id = ?", id);
    }

    private String applicationStatus(UUID id) {
        return jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, id);
    }

    private UUID user(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Test korisnik', ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", role, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private UUID opportunity() {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, published_at)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days', 'ONLINE', 'https://example.org',
                    'OPEN', now())
                """, id, organizer, typeId);
        return id;
    }

    private UUID application(UUID opportunityId) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id) VALUES (?, ?, ?)",
                id, opportunityId, artist);
        return id;
    }

    private UUID artwork(String visibility) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility)
                VALUES (?, ?, 'Test djelo', 2024, 'Ulje', ?)
                """, id, artist, visibility);
        return id;
    }

    private UUID image(UUID artworkId) throws IOException {
        UUID fileId = UUID.randomUUID();
        String storageKey = "artwork_image/" + fileId + ".png";
        Path target = storage.getRoot().resolve(storageKey);
        Files.createDirectories(target.getParent());
        Files.write(target, PNG);
        writtenFiles.add(target);
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'ARTWORK_IMAGE', 'slika.png', 'image/png', ?, ?)
                """, fileId, artist, PNG.length, storageKey);
        jdbc.update("""
                INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text)
                VALUES (?, ?, ?, 0, 'Test slika')
                """, UUID.randomUUID(), artworkId, fileId);
        return fileId;
    }
}
