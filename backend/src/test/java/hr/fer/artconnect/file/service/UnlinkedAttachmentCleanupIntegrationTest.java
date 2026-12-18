package hr.fer.artconnect.file.service;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class UnlinkedAttachmentCleanupIntegrationTest extends IntegrationTestBase {
    private final Map<UUID, String> storageKeys = new HashMap<>();

    @TempDir
    static Path storageRoot;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    StoredFileRepository storedFiles;

    @Autowired
    UnlinkedAttachmentCleanupService cleanup;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("artconnect.storage.root", () -> storageRoot.toString());
    }

    @Test
    void briseSamoNevezaniStariPrilogPrijave() throws Exception {
        UUID artist = loginAs("ARTIST");
        UUID oldUnlinked = insertStoredFile(artist, "APPLICATION_ATTACHMENT",
                "stari.pdf", "application/pdf", OffsetDateTime.now().minusHours(25));
        UUID youngUnlinked = insertStoredFile(artist, "APPLICATION_ATTACHMENT",
                "mladi.pdf", "application/pdf", OffsetDateTime.now().minusHours(1));
        UUID oldAttached = insertStoredFile(artist, "APPLICATION_ATTACHMENT",
                "vezani.pdf", "application/pdf", OffsetDateTime.now().minusHours(25));
        UUID oldArtworkImage = insertStoredFile(artist, "ARTWORK_IMAGE",
                "djelo.png", "image/png", OffsetDateTime.now().minusHours(25));

        linkAttachment(oldAttached);
        writeDisk(oldUnlinked);
        writeDisk(youngUnlinked);
        writeDisk(oldAttached);
        writeDisk(oldArtworkImage);

        assertThat(cleanup.cleanup()).isEqualTo(1);

        assertThat(storedFiles.findById(oldUnlinked)).isEmpty();
        assertThat(storedFiles.findById(youngUnlinked)).isPresent();
        assertThat(storedFiles.findById(oldAttached)).isPresent();
        assertThat(storedFiles.findById(oldArtworkImage)).isPresent();
        assertThat(diskPath(oldUnlinked)).doesNotExist();
        assertThat(diskPath(youngUnlinked)).exists();
        assertThat(diskPath(oldAttached)).exists();
        assertThat(diskPath(oldArtworkImage)).exists();
    }

    private UUID insertStoredFile(UUID owner, String purpose, String name,
            String contentType, OffsetDateTime createdAt) throws Exception {
        UUID id = UUID.randomUUID();
        String key = purpose.toLowerCase() + "/" + id + (purpose.endsWith("ATTACHMENT") ? ".pdf" : ".png");
        jdbc.update("""
                INSERT INTO stored_files
                    (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key, created_at)
                VALUES (?, ?, ?, ?, ?, 1024, ?, ?)
                """, id, owner, purpose, name, contentType, key, createdAt);
        storageKeys.put(id, key);
        return id;
    }

    private void linkAttachment(UUID fileId) {
        UUID opportunityId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Organizer', 'ORGANIZER', 'ACTIVE', 'APPROVED')
                """, organizerId, organizerId + "@artconnect.test");
        jdbc.update("""
                INSERT INTO opportunities
                    (id, organizer_id, type_id, title, description, deadline,
                     location_type, online_url, status, hidden_by_admin)
                VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days',
                        'ONLINE', 'https://example.org', 'PREPARATION', false)
                """, opportunityId, organizerId, typeId);
        UUID applicationId = UUID.randomUUID();
        UUID artistId = jdbc.queryForObject(
                "SELECT owner_id FROM stored_files WHERE id = ?", UUID.class, fileId);
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status)
                VALUES (?, ?, ?, 'SUBMITTED')
                """, applicationId, opportunityId, artistId);
        UUID requirementId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements
                    (id, opportunity_id, label, type, max_count, required, position)
                VALUES (?, ?, 'Prilog', 'PDF', 1, true, 0)
                """, requirementId, opportunityId);
        jdbc.update("""
                INSERT INTO application_items
                    (id, application_id, requirement_id, file_id, position)
                VALUES (?, ?, ?, ?, 0)
                """, UUID.randomUUID(), applicationId, requirementId, fileId);
    }

    private void writeDisk(UUID fileId) throws Exception {
        Files.createDirectories(diskPath(fileId).getParent());
        Files.write(diskPath(fileId), "test".getBytes());
    }

    private Path diskPath(UUID fileId) {
        String key = storageKeys.get(fileId);
        return storageRoot.resolve(key);
    }
}
