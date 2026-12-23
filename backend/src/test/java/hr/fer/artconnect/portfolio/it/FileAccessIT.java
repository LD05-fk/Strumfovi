package hr.fer.artconnect.portfolio.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

/** PORT-04: stvarno učitana slika i pristup datoteci kroz spremljene korisničke sesije. */
@ActiveProfiles("dev")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class FileAccessIT extends IntegrationTestBase {
    @TempDir
    static Path storageRoot;

    // Spring i servis pohrane od početka koriste samo privremenu mapu ove klase.
    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("artconnect.storage.root", () -> storageRoot.toString());
    }

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ObjectMapper objectMapper;

    private PortfolioFixtures fixtures;
    private final List<UUID> applicationIds = new ArrayList<>();
    private final List<UUID> requirementIds = new ArrayList<>();
    private final List<UUID> opportunityIds = new ArrayList<>();

    @BeforeEach
    void prepareFixtures() {
        fixtures = new PortfolioFixtures(jdbc, mockMvc);
    }

    @AfterEach
    void removeFixtures() {
        for (UUID applicationId : applicationIds) {
            jdbc.update("DELETE FROM application_items WHERE application_id = ?", applicationId);
            jdbc.update("DELETE FROM applications WHERE id = ?", applicationId);
        }
        for (UUID requirementId : requirementIds) {
            jdbc.update("DELETE FROM application_requirements WHERE id = ?", requirementId);
        }
        for (UUID opportunityId : opportunityIds) {
            jdbc.update("DELETE FROM opportunities WHERE id = ?", opportunityId);
        }
        applicationIds.clear();
        requirementIds.clear();
        opportunityIds.clear();
        fixtures.cleanup();
        // JUnit uklanja @TempDir i kod pada testa, uključujući spremljene slike.
    }

    @Test
    void javneSlikeSePosluzujuAPrivatneVideSamoVlasnikIAdministrator() throws Exception {
        UUID artistId = fixtures.user("ARTIST", "ACTIVE");
        UUID artworkId = fixtures.artwork(artistId, OffsetDateTime.now());
        var owner = fixtures.login(artistId);
        var other = fixtures.login(fixtures.user("ARTIST", "ACTIVE"));
        var admin = fixtures.login(fixtures.user("ADMIN", "ACTIVE"));

        // Oba formata stvarno učitavamo. GET mora vratiti izvorne bajtove i pravi tip.
        for (String extension : new String[] {"jpg", "png"}) {
            byte[] image = Files.readAllBytes(Path.of("src/test/resources/files/small." + extension));
            String response = fixtures.uploadImage(artworkId, owner, "art." + extension, image)
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            String url = objectMapper.readTree(response).get("file").get("url").asText();
            mockMvc.perform(get(url))
                    .andExpect(status().isOk())
                    .andExpect(content().bytes(image))
                    .andExpect(content().contentType(extension.equals("jpg") ? "image/jpeg" : "image/png"))
                    .andExpect(header().longValue("Content-Length", image.length))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Cache-Control", "public, max-age=3600"));
        }

        // Vlasnik mijenja vidljivost putem API-ja; ista URL adresa slike više nije javna.
        mockMvc.perform(put("/api/v1/artworks/{id}", artworkId)
                        .cookie(owner.session(), owner.csrf())
                        .header("X-XSRF-TOKEN", owner.csrf().getValue())
                        .contentType("application/json")
                        .content("""
                                {"title":"Privatni motivi","year":2024,"technique":"Akril",
                                 "visibility":"PRIVATE"}
                                """))
                .andExpect(status().isOk());
        var files = jdbc.queryForList(
                "SELECT file_id FROM artwork_images WHERE artwork_id = ?", UUID.class, artworkId);
        assertThat(files).hasSize(2);
        for (UUID fileId : files) {
            String url = "/api/v1/files/" + fileId;
            mockMvc.perform(get(url)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
            mockMvc.perform(get(url).cookie(other.session())).andExpect(status().isNotFound());
            for (var viewer : new PortfolioFixtures.UserSession[] {owner, admin}) {
                mockMvc.perform(get(url).cookie(viewer.session()))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Cache-Control", "private, no-store"));
            }
        }
    }

    @Test
    void organizatorPrilikeVidiPovuceniPrilogIPrivatnoDjelo() throws Exception {
        UUID artistId = fixtures.user("ARTIST", "ACTIVE");
        UUID organizerId = fixtures.user("ORGANIZER", "ACTIVE");
        UUID otherOrganizerId = fixtures.user("ORGANIZER", "ACTIVE");
        UUID otherArtistId = fixtures.user("ARTIST", "ACTIVE");
        UUID adminId = fixtures.user("ADMIN", "ACTIVE");
        var owner = fixtures.login(artistId);
        var organizer = fixtures.login(organizerId);
        var otherOrganizer = fixtures.login(otherOrganizerId);
        var otherArtist = fixtures.login(otherArtistId);
        var admin = fixtures.login(adminId);

        UUID opportunityId = opportunity(organizerId);
        UUID withdrawnApplicationId = application(opportunityId, artistId, "WITHDRAWN");
        UUID fileRequirementId = requirement(opportunityId);
        UUID artworkRequirementId = requirement(opportunityId);

        byte[] pdf = "%PDF-1.7 test".getBytes(StandardCharsets.UTF_8);
        UUID attachmentId = storedFile(artistId, "APPLICATION_ATTACHMENT", "prilog.pdf",
                "application/pdf", pdf);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, file_id, position)
                VALUES (?, ?, ?, ?, 0)
                """, UUID.randomUUID(), withdrawnApplicationId, fileRequirementId, attachmentId);

        byte[] image = Files.readAllBytes(Path.of("src/test/resources/files/small.png"));
        UUID artworkId = fixtures.artwork(artistId, OffsetDateTime.now());
        jdbc.update("UPDATE artworks SET visibility = 'PRIVATE' WHERE id = ?", artworkId);
        UUID artworkImageId = storedFile(artistId, "ARTWORK_IMAGE", "privatno.png", "image/png", image);
        jdbc.update("""
                INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text)
                VALUES (?, ?, ?, 0, 'Privatno djelo')
                """, UUID.randomUUID(), artworkId, artworkImageId);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, artwork_id, position)
                VALUES (?, ?, ?, ?, 1)
                """, UUID.randomUUID(), withdrawnApplicationId, artworkRequirementId, artworkId);

        String attachmentUrl = "/api/v1/files/" + attachmentId;
        mockMvc.perform(get(attachmentUrl).cookie(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdf))
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("inline")));
        mockMvc.perform(get(attachmentUrl).cookie(owner.session())).andExpect(status().isOk());
        mockMvc.perform(get(attachmentUrl).cookie(admin.session())).andExpect(status().isOk());
        for (var viewer : new PortfolioFixtures.UserSession[] {otherOrganizer, otherArtist}) {
            mockMvc.perform(get(attachmentUrl).cookie(viewer.session()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }
        mockMvc.perform(get(attachmentUrl))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        UUID missingAttachmentId = UUID.randomUUID();
        UUID missingRequirementId = requirement(opportunityId);
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'APPLICATION_ATTACHMENT', 'nedostaje.pdf', 'application/pdf', 10, ?)
                """, missingAttachmentId, artistId, missingAttachmentId.toString());
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, file_id, position)
                VALUES (?, ?, ?, ?, 2)
                """, UUID.randomUUID(), withdrawnApplicationId, missingRequirementId, missingAttachmentId);
        mockMvc.perform(get("/api/v1/files/" + missingAttachmentId).cookie(organizer.session()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        String artworkUrl = "/api/v1/files/" + artworkImageId;
        mockMvc.perform(get(artworkUrl).cookie(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(image))
                .andExpect(content().contentType("image/png"));
        mockMvc.perform(get(artworkUrl).cookie(owner.session())).andExpect(status().isOk());
        mockMvc.perform(get(artworkUrl).cookie(admin.session())).andExpect(status().isOk());
        for (var viewer : new PortfolioFixtures.UserSession[] {otherOrganizer, otherArtist}) {
            mockMvc.perform(get(artworkUrl).cookie(viewer.session()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }
        mockMvc.perform(get(artworkUrl))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));

        UUID hiddenArtworkId = fixtures.artwork(artistId, OffsetDateTime.now());
        UUID hiddenRequirementId = requirement(opportunityId);
        jdbc.update("UPDATE artworks SET visibility = 'PRIVATE', hidden_by_admin = true WHERE id = ?",
                hiddenArtworkId);
        UUID hiddenImageId = storedFile(artistId, "ARTWORK_IMAGE", "skriveno.png", "image/png", image);
        jdbc.update("""
                INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text)
                VALUES (?, ?, ?, 0, 'Skriveno djelo')
                """, UUID.randomUUID(), hiddenArtworkId, hiddenImageId);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, artwork_id, position)
                VALUES (?, ?, ?, ?, 2)
                """, UUID.randomUUID(), withdrawnApplicationId, hiddenRequirementId, hiddenArtworkId);
        mockMvc.perform(get("/api/v1/files/" + hiddenImageId).cookie(organizer.session()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/files/" + hiddenImageId).cookie(owner.session()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/files/" + hiddenImageId).cookie(admin.session()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/files/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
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
        opportunityIds.add(id);
        return id;
    }

    private UUID application(UUID opportunityId, UUID artistId, String applicationStatus) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, applicationStatus);
        applicationIds.add(id);
        return id;
    }

    private UUID requirement(UUID opportunityId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, 'Prilog', 'PDF', 1, ?)
                """, id, opportunityId, requirementIds.size());
        requirementIds.add(id);
        return id;
    }

    private UUID storedFile(UUID ownerId, String purpose, String name, String contentType, byte[] bytes)
            throws Exception {
        UUID id = UUID.randomUUID();
        String storageKey = id.toString();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, ownerId, purpose, name, contentType, bytes.length, storageKey);
        Files.write(storageRoot.resolve(storageKey), bytes);
        return id;
    }
}
