package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.test.web.servlet.ResultActions;

class ApplicationReadIntegrationTest extends IntegrationTestBase {
    private static final String MY_APPLICATIONS = "/api/v1/me/applications";

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired EntityManagerFactory entityManagerFactory;

    @Test
    void umjetnikVidiSvePrijaveNajnovijePrveIPrijavuNaSkrivenuPriliku() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID open = opportunity(organizer);
        UUID hidden = opportunity(organizer);
        jdbc.update("UPDATE opportunities SET hidden_by_admin = true WHERE id = ?", hidden);
        UUID archived = opportunity(organizer);
        jdbc.update("UPDATE opportunities SET archived = true WHERE id = ?", archived);
        UUID artist = loginAs("ARTIST");
        UUID oldest = application(open, artist, "SUBMITTED", "3 days");
        UUID withdrawn = application(hidden, artist, "WITHDRAWN", "2 days");
        UUID newest = application(archived, artist, "ACCEPTED", "1 day");
        application(open, user("ARTIST"), "SUBMITTED", "1 hour");

        list("").andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.pageSize").value(20))
                .andExpect(jsonPath("$.data[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.data[1].id").value(withdrawn.toString()))
                .andExpect(jsonPath("$.data[2].id").value(oldest.toString()))
                .andExpect(jsonPath("$.data[1].status").value("WITHDRAWN"))
                .andExpect(jsonPath("$.data[1].opportunity.id").value(hidden.toString()))
                .andExpect(jsonPath("$.data[1].opportunity.title").value("Prilika"))
                .andExpect(jsonPath("$.data[1].opportunity.status").value("OPEN"))
                .andExpect(jsonPath("$.data[1].artist.id").value(artist.toString()))
                .andExpect(jsonPath("$.data[1].artist.deleted").value(false))
                .andExpect(jsonPath("$.data[1].items").doesNotExist());

        list("?status=WITHDRAWN").andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].id").value(withdrawn.toString()));
        list("?status=SUBMITTED&status=ACCEPTED").andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(2))
                .andExpect(jsonPath("$.data[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.data[1].id").value(oldest.toString()));
        list("?page=2&pageSize=2").andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(oldest.toString()));
    }

    @Test
    void neispravniParametriPopisaVracaju400() throws Exception {
        loginAs("ARTIST");

        for (String query : new String[] {"?status=NEPOSTOJECI", "?page=0", "?pageSize=0", "?pageSize=101"}) {
            list(query).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void popisTraziUmjetnikaOstaliDobivaju401Ili403() throws Exception {
        mockMvc.perform(get(MY_APPLICATIONS).with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        for (String role : new String[] {"ORGANIZER", "ADMIN"}) {
            loginAs(role);
            list("").andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }
    }

    @Test
    void brojUpitaPopisaNeOvisiOBrojuPrijava() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID artist = loginAs("ARTIST");
        application(opportunity(organizer), artist, "SUBMITTED", "1 day");
        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        statistics.clear();
        list("?pageSize=1").andExpect(status().isOk());
        long oneApplication = statistics.getPrepareStatementCount();

        for (int i = 0; i < 9; i++) {
            application(opportunity(user("ORGANIZER")), artist, "SUBMITTED", i + " hours");
        }
        statistics.clear();
        // Obje stranice su pune, pa se u oba slučaja izvodi i upit za ukupan broj.
        list("?pageSize=10").andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(10));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(oneApplication);
    }

    @Test
    void detaljSadrziStavkeZahtjeveNedostajuceIPovijest() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer);
        UUID letter = requirement(opportunity, "Motivacijsko pismo", "TEXT", 1);
        UUID works = requirement(opportunity, "Djela", "PORTFOLIO_WORKS", 0);
        UUID link = requirement(opportunity, "Web stranica", "LINK", 2);
        UUID artist = user("ARTIST");
        UUID privateArtwork = artwork(artist);
        UUID image = file(artist, "ARTWORK_IMAGE");
        jdbc.update("INSERT INTO artwork_images (id, artwork_id, file_id, position, alt_text) "
                + "VALUES (?, ?, ?, 0, 'Slika')", UUID.randomUUID(), privateArtwork, image);
        UUID application = application(opportunity, artist, "NEEDS_INFO", "2 days");
        jdbc.update("UPDATE applications SET status_message = 'Dodajte web stranicu.' WHERE id = ?", application);
        jdbc.update("INSERT INTO application_items (id, application_id, requirement_id, text_value, position) "
                + "VALUES (?, ?, ?, 'Pismo', 0)", UUID.randomUUID(), application, letter);
        jdbc.update("INSERT INTO application_items (id, application_id, requirement_id, artwork_id, position) "
                + "VALUES (?, ?, ?, ?, 0)", UUID.randomUUID(), application, works, privateArtwork);
        history(application, null, "SUBMITTED", null, artist, "2 days");
        history(application, "SUBMITTED", "NEEDS_INFO", "Dodajte web stranicu.", null, "1 day");

        for (UUID viewer : new UUID[] {organizer, artist, loginAs("ADMIN")}) {
            loginAsExisting(viewer);
            detail(application).andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(application.toString()))
                    .andExpect(jsonPath("$.status").value("NEEDS_INFO"))
                    .andExpect(jsonPath("$.statusMessage").value("Dodajte web stranicu."))
                    .andExpect(jsonPath("$.opportunity.id").value(opportunity.toString()))
                    .andExpect(jsonPath("$.artist.id").value(artist.toString()))
                    .andExpect(jsonPath("$.items.length()").value(2))
                    .andExpect(jsonPath("$.items[0].requirementId").value(works.toString()))
                    .andExpect(jsonPath("$.items[0].artwork.id").value(privateArtwork.toString()))
                    .andExpect(jsonPath("$.items[0].artwork.visibility").value("PRIVATE"))
                    .andExpect(jsonPath("$.items[0].artwork.images[0].file.id").value(image.toString()))
                    .andExpect(jsonPath("$.items[0].file").doesNotExist())
                    .andExpect(jsonPath("$.items[1].requirementId").value(letter.toString()))
                    .andExpect(jsonPath("$.items[1].textValue").value("Pismo"))
                    .andExpect(jsonPath("$.requirements.length()").value(3))
                    .andExpect(jsonPath("$.requirements[0].id").value(works.toString()))
                    .andExpect(jsonPath("$.requirements[2].id").value(link.toString()))
                    .andExpect(jsonPath("$.missingRequirementIds.length()").value(1))
                    .andExpect(jsonPath("$.missingRequirementIds[0]").value(link.toString()))
                    .andExpect(jsonPath("$.history.length()").value(2))
                    .andExpect(jsonPath("$.history[0].toStatus").value("SUBMITTED"))
                    .andExpect(jsonPath("$.history[0].bySystem").value(false))
                    .andExpect(jsonPath("$.history[1].fromStatus").value("SUBMITTED"))
                    .andExpect(jsonPath("$.history[1].message").value("Dodajte web stranicu."))
                    .andExpect(jsonPath("$.history[1].bySystem").value(true));
        }
    }

    @Test
    void detaljObrisanogPrilogaIZavrseneIliPrijaveObrisanogUmjetnika() throws Exception {
        UUID organizer = user("ORGANIZER");
        UUID opportunity = opportunity(organizer);
        UUID images = requirement(opportunity, "Fotografije", "IMAGES", 0);
        UUID artist = user("ARTIST");
        UUID attachment = file(artist, "APPLICATION_ATTACHMENT");
        UUID application = application(opportunity, artist, "REJECTED", "1 day");
        jdbc.update("INSERT INTO application_items (id, application_id, requirement_id, file_id, position) "
                + "VALUES (?, ?, ?, ?, 0)", UUID.randomUUID(), application, images, attachment);
        jdbc.update("DELETE FROM stored_files WHERE id = ?", attachment);
        jdbc.update("UPDATE users SET status = 'DELETED' WHERE id = ?", artist);
        loginAsExisting(organizer);

        detail(application).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].file").doesNotExist())
                .andExpect(jsonPath("$.items[0].artwork").doesNotExist())
                .andExpect(jsonPath("$.missingRequirementIds").isEmpty())
                .andExpect(jsonPath("$.artist.deleted").value(true))
                .andExpect(jsonPath("$.artist.displayName").value("Obrisani korisnik"));
    }

    @Test
    void detaljTudePrijaveVraca403ANepostojeceIli404Ili401() throws Exception {
        UUID opportunity = opportunity(user("ORGANIZER"));
        UUID application = application(opportunity, user("ARTIST"), "SUBMITTED", "1 day");

        mockMvc.perform(get("/api/v1/applications/" + application).with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        for (String role : new String[] {"ARTIST", "ORGANIZER"}) {
            loginAs(role);
            detail(application).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }

        loginAs("ADMIN");
        for (String id : new String[] {UUID.randomUUID().toString(), "nije-uuid"}) {
            mockMvc.perform(get("/api/v1/applications/" + id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
        }
    }

    private ResultActions list(String query) throws Exception {
        return mockMvc.perform(get(MY_APPLICATIONS + query));
    }

    private ResultActions detail(UUID applicationId) throws Exception {
        return mockMvc.perform(get("/api/v1/applications/" + applicationId));
    }

    private void loginAsExisting(UUID userId) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(userId).orElseThrow()));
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

    private UUID requirement(UUID opportunityId, String label, String type, int position) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, ?, ?, 1, ?)
                """, id, opportunityId, label, type, position);
        return id;
    }

    private UUID application(UUID opportunityId, UUID artistId, String status, String age) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status, created_at, submitted_at)
                VALUES (?, ?, ?, ?, now() - CAST(? AS interval), now() - CAST(? AS interval))
                """, id, opportunityId, artistId, status, age, age);
        return id;
    }

    private void history(UUID applicationId, String from, String to, String message, UUID changedBy, String age) {
        jdbc.update("""
                INSERT INTO application_status_history
                    (id, application_id, from_status, to_status, message, changed_by, changed_at)
                VALUES (?, ?, ?, ?, ?, ?, now() - CAST(? AS interval))
                """, UUID.randomUUID(), applicationId, from, to, message, changedBy, age);
    }

    private UUID file(UUID ownerId, String purpose) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, ?, 'prilog.png', 'image/png', 1024, ?)
                """, id, ownerId, purpose, "prilozi/" + id);
        return id;
    }

    private UUID artwork(UUID artistId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility)
                VALUES (?, ?, 'Privatno djelo', 2024, 'Ulje', 'PRIVATE')
                """, id, artistId);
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
