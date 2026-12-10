package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.artwork.domain.ArtworkVisibility;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.catalog.domain.ArtFieldRepository;
import hr.fer.artconnect.catalog.domain.OpportunityTypeRepository;
import hr.fer.artconnect.file.domain.FilePurpose;
import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Shema prijava (APP-01-DB): mapiranje entiteta i ograničenja koja baza mora sama provoditi. */
class ApplicationSchemaIntegrationTest extends IntegrationTestBase {
    @Autowired ApplicationRequirementRepository requirements;
    @Autowired ApplicationRepository applications;
    @Autowired ApplicationItemRepository items;
    @Autowired ApplicationStatusHistoryRepository history;
    @Autowired OpportunityRepository opportunities;
    @Autowired ArtworkRepository artworks;
    @Autowired StoredFileRepository files;
    @Autowired UserRepository users;
    @Autowired OpportunityTypeRepository types;
    @Autowired ArtFieldRepository artFields;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @Test
    @Transactional
    void spremaPrijavuSPrilozimaIPovijescu() {
        User organizer = user("ORGANIZER");
        User artist = user("ARTIST");
        Opportunity opportunity = opportunity(organizer);
        ApplicationRequirement pismo = requirements.save(ApplicationRequirement.create(
                opportunity, "Motivacijsko pismo", RequirementType.TEXT, (short) 1, true, (short) 0));
        ApplicationRequirement slike = requirements.save(ApplicationRequirement.create(
                opportunity, "Fotografije radova", RequirementType.IMAGES, (short) 3, true, (short) 1));

        Application application = applications.save(Application.create(opportunity, artist));
        StoredFile file = files.save(new StoredFile(artist, FilePurpose.APPLICATION_ATTACHMENT,
                "rad.png", "image/png", 2048L, "prilozi/" + UUID.randomUUID()));
        Artwork artwork = artworks.save(Artwork.create(artist, "Plavi horizont", (short) 2024,
                "Akril na platnu", null, null, ArtworkVisibility.PRIVATE));
        items.save(ApplicationItem.ofText(application, pismo, "Prijavljujem se jer...", (short) 0));
        items.save(ApplicationItem.ofFile(application, slike, file, (short) 1));
        items.save(ApplicationItem.ofArtwork(application, slike, artwork, (short) 2));
        history.save(ApplicationStatusHistory.record(application, null, ApplicationStatus.SUBMITTED, null, artist));
        application.changeStatus(ApplicationStatus.ACCEPTED, "Čestitamo!");
        applications.save(application);
        history.save(ApplicationStatusHistory.record(application, ApplicationStatus.SUBMITTED,
                ApplicationStatus.ACCEPTED, "Čestitamo!", organizer));

        entityManager.flush();
        entityManager.clear();

        Application loaded = applications.findById(application.getId()).orElseThrow();
        assertThat(loaded.getOpportunity().getId()).isEqualTo(opportunity.getId());
        assertThat(loaded.getArtist().getId()).isEqualTo(artist.getId());
        assertThat(loaded.getStatus()).isEqualTo(ApplicationStatus.ACCEPTED);
        assertThat(loaded.getStatusMessage()).isEqualTo("Čestitamo!");
        assertThat(loaded.getSubmittedAt()).isNotNull();
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getDecidedAt()).isNotNull();

        assertThat(requirements.findAllByOpportunity_IdOrderByPositionAsc(opportunity.getId()))
                .extracting(ApplicationRequirement::getLabel)
                .containsExactly("Motivacijsko pismo", "Fotografije radova");
        assertThat(requirements.findById(pismo.getId()).orElseThrow().getMaxCount()).isEqualTo((short) 1);
        assertThat(requirements.findById(pismo.getId()).orElseThrow().isRequired()).isTrue();

        List<ApplicationItem> loadedItems = items.findAllByApplication_IdOrderByPositionAsc(application.getId());
        assertThat(loadedItems).hasSize(3);
        assertThat(loadedItems.getFirst().getTextValue()).isEqualTo("Prijavljujem se jer...");
        assertThat(loadedItems.getFirst().getRequirement().getId()).isEqualTo(pismo.getId());
        assertThat(loadedItems.get(1).getFile().getId()).isEqualTo(file.getId());
        assertThat(loadedItems.get(2).getArtwork().getId()).isEqualTo(artwork.getId());

        assertThat(history.findAllByApplication_IdOrderByChangedAtAsc(application.getId()))
                .extracting(ApplicationStatusHistory::getFromStatus, ApplicationStatusHistory::getToStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(null, ApplicationStatus.SUBMITTED),
                        org.assertj.core.groups.Tuple.tuple(ApplicationStatus.SUBMITTED, ApplicationStatus.ACCEPTED));
        assertThat(applications.findByOpportunity_IdAndArtist_IdAndStatusNot(
                opportunity.getId(), artist.getId(), ApplicationStatus.WITHDRAWN)).isPresent();
    }

    @Test
    void dopustaSamoJednuNepovucenuPrijavuPoUmjetnikuIPrilici() {
        UUID opportunityId = opportunityId();
        UUID artistId = userId("ARTIST");
        insertApplication(opportunityId, artistId, "SUBMITTED");

        assertThatThrownBy(() -> insertApplication(opportunityId, artistId, "SUBMITTED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertApplication(opportunityId, artistId, "REJECTED"))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("UPDATE applications SET status = 'WITHDRAWN' WHERE opportunity_id = ? AND artist_id = ?",
                opportunityId, artistId);
        insertApplication(opportunityId, artistId, "WITHDRAWN");
        insertApplication(opportunityId, artistId, "SUBMITTED");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications WHERE artist_id = ?",
                Integer.class, artistId)).isEqualTo(3);
    }

    @Test
    void odbijaStavkuSDvijeVrijednostiIPredugTekst() {
        UUID requirementId = requirementId(opportunityId());
        UUID applicationId = insertApplication(requirementOpportunity(requirementId), userId("ARTIST"), "SUBMITTED");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, text_value, url_value)
                VALUES (?, ?, ?, 'tekst', 'https://example.org')
                """, UUID.randomUUID(), applicationId, requirementId))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, text_value)
                VALUES (?, ?, ?, ?)
                """, UUID.randomUUID(), applicationId, requirementId, "x".repeat(5001)))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, text_value)
                VALUES (?, ?, ?, 'tekst')
                """, UUID.randomUUID(), applicationId, requirementId);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_items WHERE application_id = ?",
                Integer.class, applicationId)).isEqualTo(1);
    }

    @Test
    void brisanjeDatotekeOstavljaStavkuBezVrijednosti() {
        UUID opportunityId = opportunityId();
        UUID artistId = userId("ARTIST");
        UUID requirementId = requirementId(opportunityId);
        UUID applicationId = insertApplication(opportunityId, artistId, "SUBMITTED");
        UUID fileId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'APPLICATION_ATTACHMENT', 'rad.pdf', 'application/pdf', 1024, ?)
                """, fileId, artistId, "prilozi/" + fileId);
        UUID itemId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, file_id)
                VALUES (?, ?, ?, ?)
                """, itemId, applicationId, requirementId, fileId);

        jdbc.update("DELETE FROM stored_files WHERE id = ?", fileId);

        assertThat(jdbc.queryForObject("SELECT file_id FROM application_items WHERE id = ?", UUID.class, itemId))
                .isNull();
    }

    @Test
    void odbijaMaxCountIzvanGranica() {
        UUID opportunityId = opportunityId();

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count)
                VALUES (?, ?, 'Previše slika', 'IMAGES', 11)
                """, UUID.randomUUID(), opportunityId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count)
                VALUES (?, ?, 'Nula slika', 'IMAGES', 0)
                """, UUID.randomUUID(), opportunityId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type)
                VALUES (?, ?, 'Nepoznata vrsta', 'VIDEO')
                """, UUID.randomUUID(), opportunityId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User user(String role) {
        return users.findById(userId(role)).orElseThrow();
    }

    private UUID userId(String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Test prijave', ?, 'ACTIVE', ?)
                """, id, id + "@artconnect.test", role, "ORGANIZER".equals(role) ? "APPROVED" : null);
        return id;
    }

    private Opportunity opportunity(User organizer) {
        OffsetDateTime now = OffsetDateTime.now();
        return opportunities.save(Opportunity.create(organizer, types.findAll().getFirst(),
                Set.of(artFields.findAll().getFirst()), "Izložba", "Opis izložbe", now.plusDays(10),
                null, null, Location.online("https://example.org/event"), now.plusDays(20), now.plusDays(21), now));
    }

    private UUID opportunityId() {
        UUID organizerId = userId("ORGANIZER");
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                        location_type, online_url, status)
                VALUES (?, ?, ?, 'Izložba', 'Opis', now() + interval '10 days',
                        'ONLINE', 'https://example.org/event', 'OPEN')
                """, id, organizerId, types.findAll().getFirst().getId());
        return id;
    }

    private UUID requirementId(UUID opportunityId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count)
                VALUES (?, ?, 'Motivacijsko pismo', 'TEXT', 1)
                """, id, opportunityId);
        return id;
    }

    private UUID requirementOpportunity(UUID requirementId) {
        return jdbc.queryForObject("SELECT opportunity_id FROM application_requirements WHERE id = ?",
                UUID.class, requirementId);
    }

    private UUID insertApplication(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }
}
