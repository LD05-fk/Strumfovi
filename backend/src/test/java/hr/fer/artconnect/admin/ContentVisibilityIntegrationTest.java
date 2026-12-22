package hr.fer.artconnect.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.file.service.FileStorageProperties;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * ADM-01-BE5: sadržaj skriven od administratora i sadržaj blokiranih korisnika ne pojavljuje se na
 * javnim endpointima. Svaki slučaj prolazi pozivatelje anoniman posjetitelj, vlasnik, drugi korisnik i
 * administrator. Blokada se ovdje postavlja izravno u bazi, pa prilika blokiranog organizatora ostaje
 * {@code OPEN} i 404 je posljedica samo pravila vidljivosti; tok kroz administratorske rute pokriva
 * {@link #nakonOdblokiranjaSadrzajJePonovnoJavnoVidljiv()}.
 */
class ContentVisibilityIntegrationTest extends IntegrationTestBase {
    private static final String OPPORTUNITIES = "/api/v1/opportunities";
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x01};

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    // Zajednički kontekst testova i njegov korijen pohrane: vlastiti @TempDir tražio bi novi kontekst,
    // a svaki kontekst drži svoje veze prema istoj testnoj bazi.
    @Autowired FileStorageProperties storage;

    private final List<Path> writtenFiles = new ArrayList<>();

    private UUID organizer;
    private UUID otherOrganizer;
    private UUID artist;
    private UUID otherArtist;
    private UUID admin;

    @BeforeEach
    void users() {
        organizer = user("ORGANIZER");
        otherOrganizer = user("ORGANIZER");
        artist = user("ARTIST");
        otherArtist = user("ARTIST");
        admin = user("ADMIN");
    }

    @AfterEach
    void deleteWrittenFiles() throws IOException {
        for (Path file : writtenFiles) {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void skrivenaPrilikaNijeUPretraziADetaljVideSamoVlasnikIAdministrator() throws Exception {
        UUID visible = opportunity(organizer, false);
        UUID hidden = opportunity(organizer, true);

        // Javna pretraga jednaka je za sve: ni vlasnik ni administrator ovdje ne vide skrivenu priliku.
        for (RequestPostProcessor viewer : List.of(anonymous(), as(otherOrganizer), as(organizer), as(admin))) {
            search(viewer).andExpect(status().isOk())
                    .andExpect(jsonPath("$.meta.total").value(1))
                    .andExpect(jsonPath("$.data[0].id").value(visible.toString()));
        }
        for (RequestPostProcessor viewer : List.of(anonymous(), as(otherOrganizer), as(otherArtist))) {
            expectNotFound(get(OPPORTUNITIES + "/{id}", hidden).with(viewer));
        }
        for (RequestPostProcessor viewer : List.of(as(organizer), as(admin))) {
            mockMvc.perform(get(OPPORTUNITIES + "/{id}", hidden).with(viewer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(hidden.toString()))
                    .andExpect(jsonPath("$.hiddenByAdmin").value(true));
        }

        expectNotFound(apply(hidden));
        mockMvc.perform(apply(visible)).andExpect(status().isCreated());
    }

    @Test
    void prilikuBlokiranogOrganizatoraVidiSamoAdministrator() throws Exception {
        UUID opportunity = opportunity(organizer, false);
        block(organizer);

        for (RequestPostProcessor viewer : List.of(anonymous(), as(otherOrganizer), as(admin))) {
            search(viewer).andExpect(status().isOk()).andExpect(jsonPath("$.meta.total").value(0));
        }
        for (RequestPostProcessor viewer : List.of(anonymous(), as(otherOrganizer), as(otherArtist))) {
            expectNotFound(get(OPPORTUNITIES + "/{id}", opportunity).with(viewer));
        }
        expectBlocked(get(OPPORTUNITIES + "/{id}", opportunity).with(as(organizer)));
        mockMvc.perform(get(OPPORTUNITIES + "/{id}", opportunity).with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(opportunity.toString()));

        expectNotFound(apply(opportunity));
    }

    @Test
    void skrivenoDjeloNijeUPortfolijuADetaljISlikuVideSamoVlasnikIAdministrator() throws Exception {
        UUID visible = artwork(artist, "PUBLIC", false);
        UUID visibleImage = image(artist, visible);
        UUID hidden = artwork(artist, "PUBLIC", true);
        UUID hiddenImage = image(artist, hidden);
        // Privatno djelo priloženo uz prijavu organizator prilike inače smije vidjeti, ali ne kad je skriveno.
        UUID hiddenAttached = artwork(artist, "PRIVATE", true);
        UUID hiddenAttachedImage = image(artist, hiddenAttached);
        attachToApplication(hiddenAttached, opportunity(organizer, false));

        for (RequestPostProcessor viewer : List.of(anonymous(), as(otherArtist), as(organizer))) {
            mockMvc.perform(get("/api/v1/artists/{id}", artist).with(viewer)).andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/artists/{id}/artworks", artist).with(viewer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.meta.total").value(1))
                    .andExpect(jsonPath("$.data[0].id").value(visible.toString()));
            expectNotFound(get("/api/v1/artworks/{id}", hidden).with(viewer));
            expectNotFound(get("/api/v1/files/{id}", hiddenImage).with(viewer));
            expectNotFound(get("/api/v1/files/{id}", hiddenAttachedImage).with(viewer));
            mockMvc.perform(get("/api/v1/files/{id}", visibleImage).with(viewer)).andExpect(status().isOk());
        }
        for (RequestPostProcessor viewer : List.of(as(artist), as(admin))) {
            mockMvc.perform(get("/api/v1/artists/{id}/artworks", artist).with(viewer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.meta.total").value(3));
            mockMvc.perform(get("/api/v1/artworks/{id}", hidden).with(viewer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.hiddenByAdmin").value(true));
            mockMvc.perform(get("/api/v1/files/{id}", hiddenImage).with(viewer)).andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/files/{id}", hiddenAttachedImage).with(viewer)).andExpect(status().isOk());
        }
    }

    @Test
    void sadrzajBlokiranogUmjetnikaVidiSamoAdministrator() throws Exception {
        UUID artwork = artwork(artist, "PUBLIC", false);
        UUID image = image(artist, artwork);
        attachToApplication(artwork, opportunity(organizer, false));
        block(artist);
        List<String> paths = List.of("/api/v1/artists/" + artist, "/api/v1/artists/" + artist + "/artworks",
                "/api/v1/artworks/" + artwork, "/api/v1/files/" + image);

        for (String path : paths) {
            // Ni organizator prilike na koju je djelo priloženo ne vidi sliku blokiranog umjetnika.
            for (RequestPostProcessor viewer : List.of(anonymous(), as(otherArtist), as(organizer))) {
                expectNotFound(get(path).with(viewer));
            }
            // Blokiranog vlasnika filter odbija prije pravila vidljivosti.
            expectBlocked(get(path).with(as(artist)));
            mockMvc.perform(get(path).with(as(admin))).andExpect(status().isOk());
        }
    }

    @Test
    void nakonOdblokiranjaSadrzajJePonovnoJavnoVidljiv() throws Exception {
        UUID opportunity = opportunity(organizer, false);
        UUID artwork = artwork(artist, "PUBLIC", false);
        UUID image = image(artist, artwork);
        List<String> paths = List.of(OPPORTUNITIES + "/" + opportunity, "/api/v1/artists/" + artist,
                "/api/v1/artists/" + artist + "/artworks", "/api/v1/artworks/" + artwork, "/api/v1/files/" + image);

        adminAction(organizer, "block").andExpect(status().isOk());
        adminAction(artist, "block").andExpect(status().isOk());
        for (String path : paths) {
            expectNotFound(get(path).with(anonymous()));
        }

        adminAction(organizer, "unblock").andExpect(status().isOk());
        adminAction(artist, "unblock").andExpect(status().isOk());
        for (String path : paths) {
            for (RequestPostProcessor viewer : List.of(anonymous(), as(otherArtist))) {
                mockMvc.perform(get(path).with(viewer)).andExpect(status().isOk());
            }
        }
        // Blokada je zatvorila otvorenu priliku; odblokiranje je ne otvara, ali je vraća u javnu pretragu.
        mockMvc.perform(get(OPPORTUNITIES).param("statuses", "CLOSED").with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].id").value(opportunity.toString()))
                .andExpect(jsonPath("$.data[0].status").value("CLOSED"));
        mockMvc.perform(get("/api/v1/artists/{id}/artworks", artist).with(anonymous()))
                .andExpect(jsonPath("$.meta.total").value(1));
    }

    private ResultActions search(RequestPostProcessor viewer) throws Exception {
        return mockMvc.perform(get(OPPORTUNITIES).with(viewer));
    }

    private MockHttpServletRequestBuilder apply(UUID opportunityId) {
        return post(OPPORTUNITIES + "/{id}/applications", opportunityId)
                .with(as(otherArtist)).with(withCsrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}");
    }

    private ResultActions adminAction(UUID userId, String action) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/users/{id}/{action}", userId, action)
                .with(as(admin)).with(withCsrf()));
    }

    private void expectNotFound(RequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    private void expectBlocked(RequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("USER_BLOCKED"));
    }

    // Korisnik se čita iz baze pri svakom zahtjevu, kao kod stvarne sesije.
    private RequestPostProcessor as(UUID userId) {
        return authentication(TestPrincipals.authentication(users.findById(userId).orElseThrow()));
    }

    private void block(UUID userId) {
        jdbc.update("UPDATE users SET status = 'BLOCKED', blocked_at = now() WHERE id = ?", userId);
    }

    private UUID user(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Test korisnik', ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", role, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private UUID opportunity(UUID organizerId, boolean hidden) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, published_at, hidden_by_admin)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days', 'ONLINE', 'https://example.org',
                    'OPEN', now(), ?)
                """, id, organizerId, typeId, hidden);
        return id;
    }

    private UUID artwork(UUID artistId, String visibility, boolean hidden) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility, hidden_by_admin)
                VALUES (?, ?, 'Test djelo', 2024, 'Ulje', ?, ?)
                """, id, artistId, visibility, hidden);
        return id;
    }

    private UUID image(UUID ownerId, UUID artworkId) throws IOException {
        UUID fileId = UUID.randomUUID();
        String storageKey = "artwork_image/" + fileId + ".png";
        Path target = storage.getRoot().resolve(storageKey);
        Files.createDirectories(target.getParent());
        Files.write(target, PNG);
        writtenFiles.add(target);
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'ARTWORK_IMAGE', 'slika.png', 'image/png', ?, ?)
                """, fileId, ownerId, PNG.length, storageKey);
        jdbc.update("""
                INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text)
                VALUES (?, ?, ?, 0, 'Test slika')
                """, UUID.randomUUID(), artworkId, fileId);
        return fileId;
    }

    // Umjetnik je djelo priložio uz prijavu na priliku, pa bi ga organizator te prilike inače smio vidjeti.
    private void attachToApplication(UUID artworkId, UUID opportunityId) {
        UUID requirement = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, 'Djela', 'PORTFOLIO_WORKS', 1, 0)
                """, requirement, opportunityId);
        UUID application = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id) VALUES (?, ?, ?)",
                application, opportunityId, artist);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, artwork_id, position)
                VALUES (?, ?, ?, ?, 0)
                """, UUID.randomUUID(), application, requirement, artworkId);
    }
}
