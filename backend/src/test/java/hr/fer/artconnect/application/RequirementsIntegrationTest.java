package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;

class RequirementsIntegrationTest extends IntegrationTestBase {
    private static final String PATH = "/api/v1/opportunities/%s/requirements";

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;

    @Test
    void javniGetVraćaZahtjeveSortiranePoPosition() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        insertRequirement(opportunity, "Drugi", "TEXT", 1, 1);
        insertRequirement(opportunity, "Prvi", "PDF", 2, 0);

        mockMvc.perform(get(path(opportunity)).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].label").value("Prvi"))
                .andExpect(jsonPath("$.data[0].position").value(0))
                .andExpect(jsonPath("$.data[1].label").value("Drugi"))
                .andExpect(jsonPath("$.data[1].position").value(1));
    }

    @Test
    void korisnikUOnboardinguDohvacaZahtjeveJavnoVidljivePrilike() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        insertRequirement(opportunity, "Životopis", "PDF", 1, 0);
        loginOnboarding();

        mockMvc.perform(get(path(opportunity)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].label").value("Životopis"))
                .andExpect(jsonPath("$.data[0].type").value("PDF"));
    }

    @Test
    void getZaSkrivenuPripremuPrimjenjujeVidljivostDetaljaPrilike() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "PREPARATION", true);
        insertRequirement(opportunity, "Uvjet", "TEXT", 1, 0);

        mockMvc.perform(get(path(opportunity)).with(anonymous()))
                .andExpect(status().isNotFound());

        loginAs("ORGANIZER");
        mockMvc.perform(get(path(opportunity)))
                .andExpect(status().isNotFound());

        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(owner).orElseThrow()));
        mockMvc.perform(get(path(opportunity)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].label").value("Uvjet"));

        loginAs("ADMIN");
        mockMvc.perform(get(path(opportunity)))
                .andExpect(status().isOk());
    }

    @Test
    void getNepostojeceIliNevidljivePrilikeVraća404() throws Exception {
        mockMvc.perform(get(path(UUID.randomUUID())).with(anonymous()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/opportunities/not-a-uuid/requirements").with(anonymous()))
                .andExpect(status().isNotFound());
    }

    @Test
    void promjenaVrsteBrišeOdgovoreAliZadržavaZapiseDatotekaIDjela()
            throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID artist = user("ARTIST");
        UUID opportunity = opportunity(owner, "PREPARATION", true);
        UUID retained = insertRequirement(opportunity, "Prije", "PDF", 1, 0);
        UUID removed = insertRequirement(opportunity, "Ukloniti", "PDF", 1, 1);
        UUID application = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id) VALUES (?, ?, ?)",
                application, opportunity, artist);
        UUID file = file(artist);
        UUID artwork = artwork(artist);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, text_value, position)
                VALUES (?, ?, ?, 'odgovor', 0)
                """, UUID.randomUUID(), application, retained);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, url_value, position)
                VALUES (?, ?, ?, 'https://example.org', 1)
                """, UUID.randomUUID(), application, retained);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, file_id, position)
                VALUES (?, ?, ?, ?, 2)
                """, UUID.randomUUID(), application, retained, file);
        jdbc.update("""
                INSERT INTO application_items (id, application_id, requirement_id, artwork_id, position)
                VALUES (?, ?, ?, ?, 3)
                """, UUID.randomUUID(), application, retained, artwork);

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[
                                  {"id":"%s","label":"  Novo  ","type":"IMAGES","maxCount":1,"required":false},
                                  {"label":"Umetnuti","type":"TEXT","maxCount":1,"required":false}
                                ]}
                                """.formatted(retained)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedApplications").value(0))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].label").value("Novo"))
                .andExpect(jsonPath("$.data[0].type").value("IMAGES"))
                .andExpect(jsonPath("$.data[0].position").value(0))
                .andExpect(jsonPath("$.data[1].label").value("Umetnuti"))
                .andExpect(jsonPath("$.data[1].position").value(1));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_requirements WHERE id = ?",
                Integer.class, removed)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_items WHERE requirement_id = ?",
                Integer.class, retained)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM stored_files WHERE id = ?",
                Integer.class, file)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM artworks WHERE id = ?",
                Integer.class, artwork)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT updated_at FROM opportunities WHERE id = ?",
                java.time.OffsetDateTime.class, opportunity)).isNotNull();
    }

    @Test
    void izmjenaObaveznostiTraziDopunuINeMijenjaOstaleStatuse() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID requirement = insertRequirement(opportunity, "Motivacijsko pismo", "TEXT", 1, 0);
        jdbc.update("UPDATE application_requirements SET required = false WHERE id = ?", requirement);
        UUID submitted = insertApplication(opportunity, user("ARTIST"), "SUBMITTED");
        UUID underReview = insertApplication(opportunity, user("ARTIST"), "UNDER_REVIEW");
        UUID needsInfo = insertApplication(opportunity, user("ARTIST"), "NEEDS_INFO");
        UUID accepted = insertApplication(opportunity, user("ARTIST"), "ACCEPTED");
        UUID rejected = insertApplication(opportunity, user("ARTIST"), "REJECTED");
        UUID withdrawn = insertApplication(opportunity, user("ARTIST"), "WITHDRAWN");
        jdbc.update("""
                UPDATE applications
                SET decided_at = now() - interval '1 day', status_message = 'Postojeća odluka'
                WHERE id IN (?, ?)
                """, accepted, rejected);
        java.time.OffsetDateTime submittedUpdatedAt = jdbc.queryForObject(
                "SELECT updated_at FROM applications WHERE id = ?", java.time.OffsetDateTime.class, submitted);

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[
                                  {"id":"%s","label":"Motivacijsko pismo","type":"TEXT","maxCount":1,"required":true}
                                ]}
                                """.formatted(requirement)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectedApplications").value(2));

        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, submitted))
                .isEqualTo("NEEDS_INFO");
        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, underReview))
                .isEqualTo("NEEDS_INFO");
        for (var entry : java.util.Map.of(
                needsInfo, "NEEDS_INFO", accepted, "ACCEPTED", rejected, "REJECTED", withdrawn, "WITHDRAWN")
                .entrySet()) {
            assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class,
                    entry.getKey())).isEqualTo(entry.getValue());
        }

        mockMvc.perform(get("/api/v1/applications/" + submitted))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEEDS_INFO"))
                .andExpect(jsonPath("$.statusMessage").value(org.hamcrest.Matchers.containsString(
                        "Motivacijsko pismo")))
                .andExpect(jsonPath("$.missingRequirementIds[0]").value(requirement.toString()))
                .andExpect(jsonPath("$.history[0].fromStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.history[0].toStatus").value("NEEDS_INFO"))
                .andExpect(jsonPath("$.history[0].message").value(org.hamcrest.Matchers.containsString(
                        "Motivacijsko pismo")))
                .andExpect(jsonPath("$.history[0].bySystem").value(true));

        assertThat(jdbc.queryForObject("SELECT updated_at FROM applications WHERE id = ?",
                java.time.OffsetDateTime.class, submitted)).isAfter(submittedUpdatedAt);
        for (UUID decidedApplication : new UUID[] {accepted, rejected}) {
            assertThat(jdbc.queryForObject("SELECT decided_at FROM applications WHERE id = ?",
                    java.time.OffsetDateTime.class, decidedApplication)).isNotNull();
            assertThat(jdbc.queryForObject("SELECT status_message FROM applications WHERE id = ?",
                    String.class, decidedApplication)).isEqualTo("Postojeća odluka");
        }
        assertThat(jdbc.queryForMap("""
                SELECT from_status, to_status, changed_by, message
                FROM application_status_history WHERE application_id = ?
                """, submitted))
                .containsEntry("from_status", "SUBMITTED")
                .containsEntry("to_status", "NEEDS_INFO")
                .containsEntry("changed_by", null)
                .containsEntry("message", jdbc.queryForObject(
                        "SELECT status_message FROM applications WHERE id = ?", String.class, submitted));
    }

    @Test
    void brisanjeZahtjevaSOdgovoromBrišeOdgovorINeMijenjaStatusPrijave() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID retained = insertRequirement(opportunity, "Biografija", "TEXT", 1, 0);
        UUID removed = insertRequirement(opportunity, "Motivacijsko pismo", "TEXT", 1, 1);
        UUID application = insertApplication(opportunity, user("ARTIST"), "SUBMITTED");
        for (UUID requirement : new UUID[] {retained, removed}) {
            jdbc.update("""
                    INSERT INTO application_items (id, application_id, requirement_id, text_value, position)
                    VALUES (?, ?, ?, 'odgovor', 0)
                    """, UUID.randomUUID(), application, requirement);
        }

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[
                                  {"id":"%s","label":"Biografija","type":"TEXT","maxCount":1,"required":true}
                                ]}
                                """.formatted(retained)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.affectedApplications").value(0));

        assertThat(jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class, application))
                .isEqualTo("SUBMITTED");
        assertThat(jdbc.queryForObject("SELECT requirement_id FROM application_items WHERE application_id = ?",
                UUID.class, application)).isEqualTo(retained);
    }

    @Test
    void istovremenaPredajaIIzmjenaZahtjevaNeOstavljaNeusklađenuSubmittedPrijavu() throws Exception {
        UUID owner = user("ORGANIZER");
        UUID artist = user("ARTIST");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID requirement = insertRequirement(opportunity, "Motivacijsko pismo", "TEXT", 1, 0);
        jdbc.update("UPDATE application_requirements SET required = false WHERE id = ?", requirement);
        var organizerAuth = TestPrincipals.authentication(users.findById(owner).orElseThrow());
        var artistAuth = TestPrincipals.authentication(users.findById(artist).orElseThrow());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> update = pool.submit(() -> {
                start.await();
                return mockMvc.perform(put(path(opportunity)).with(authentication(organizerAuth)).with(withCsrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"items":[
                                          {"id":"%s","label":"Motivacijsko pismo","type":"TEXT",
                                           "maxCount":1,"required":true}
                                        ]}
                                        """.formatted(requirement)))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> submission = pool.submit(() -> {
                start.await();
                return mockMvc.perform(post("/api/v1/opportunities/" + opportunity + "/applications")
                                .with(authentication(artistAuth)).with(withCsrf())
                                .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(update.get()).isEqualTo(200);
            assertThat(submission.get()).isIn(201, 400);
        } finally {
            pool.shutdownNow();
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications WHERE opportunity_id = ? "
                + "AND status = 'SUBMITTED'", Integer.class, opportunity)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM applications WHERE opportunity_id = ? "
                + "AND status = 'NEEDS_INFO'", Integer.class, opportunity)).isIn(0, 1);
    }

    @Test
    void prekoračenjeZbrojaVraća400INeMijenjaPostojećeZahtjeve() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID existing = insertRequirement(opportunity, "Zadržati", "TEXT", 1, 0);

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[
                                  {"label":"Slike","type":"IMAGES","maxCount":6,"required":true},
                                  {"label":"PDF","type":"PDF","maxCount":5,"required":true}
                                ]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("items"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_requirements WHERE id = ?",
                Integer.class, existing)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT label FROM application_requirements WHERE id = ?",
                String.class, existing)).isEqualTo("Zadržati");
    }

    @Test
    void granicaDatotečnihStavkiSeČitaIzPostavkiSustava() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        jdbc.update("UPDATE system_settings SET value = '5' WHERE key = 'upload.application.maxFiles'");
        try {
            mockMvc.perform(put(path(opportunity)).with(withCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"items":[
                                      {"label":"Slike","type":"IMAGES","maxCount":3,"required":true},
                                      {"label":"PDF","type":"PDF","maxCount":3,"required":true}
                                    ]}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("items"));
        } finally {
            jdbc.update("UPDATE system_settings SET value = '10' WHERE key = 'upload.application.maxFiles'");
        }
    }

    @Test
    void putValidiraOznakuBrojStavkiDuplikateITuđeIdjeve() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        UUID existing = insertRequirement(opportunity, "Zadržati", "TEXT", 1, 0);
        UUID otherOpportunity = opportunity(user("ORGANIZER"), "OPEN", false);
        UUID foreignRequirement = insertRequirement(otherOpportunity, "Tuđi", "TEXT", 1, 0);

        assertValidation(opportunity, """
                {"items":[{"label":"   ","type":"TEXT","maxCount":1,"required":true}]}
                """, "items[0].label");
        assertValidation(opportunity, """
                {"items":[{"label":"%s","type":"TEXT","maxCount":1,"required":true}]}
                """.formatted("x".repeat(201)), "items[0].label");
        assertValidation(opportunity, """
                {"items":[{"label":"Previše","type":"TEXT","maxCount":11,"required":true}]}
                """, "items[0].maxCount");
        assertValidation(opportunity, """
                {"items":[
                  {"id":"%s","label":"Prvi","type":"TEXT","maxCount":1,"required":true},
                  {"id":"%s","label":"Duplikat","type":"TEXT","maxCount":1,"required":true}
                ]}
                """.formatted(existing, existing), "items[1].id");
        assertValidation(opportunity, """
                {"items":[{"id":"%s","label":"Tuđi","type":"TEXT","maxCount":1,"required":true}]}
                """.formatted(foreignRequirement), "items[0].id");

        String item = "{\"label\":\"Zahtjev\",\"type\":\"TEXT\",\"maxCount\":1,\"required\":true}";
        String tooMany = "{\"items\":[" + String.join(",", java.util.Collections.nCopies(21, item)) + "]}";
        assertValidation(opportunity, tooMany, "items");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM application_requirements WHERE opportunity_id = ?",
                Integer.class, opportunity)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT label FROM application_requirements WHERE id = ?",
                String.class, existing)).isEqualTo("Zadržati");
    }

    @Test
    void putVraća401403I404PremaAutorizaciji() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        String body = "{\"items\":[]}";

        mockMvc.perform(put(path(opportunity)).with(anonymous()).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        loginAs("ARTIST");
        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        loginAs("ADMIN");
        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(owner).orElseThrow()));
        mockMvc.perform(put(path(UUID.randomUUID())).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void putVraćaOnboardingRequiredKorisnikuBezUloge() throws Exception {
        UUID owner = loginAs("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        loginOnboarding();

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ONBOARDING_REQUIRED"));
    }

    @Test
    void putVraca403ZaDrugogOrganizatora() throws Exception {
        UUID owner = user("ORGANIZER");
        UUID opportunity = opportunity(owner, "OPEN", false);
        loginAs("ORGANIZER");

        mockMvc.perform(put(path(opportunity)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isForbidden());
    }

    private UUID opportunity(UUID organizerId, String status, boolean hidden) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject(
                "SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (
                    id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, hidden_by_admin
                ) VALUES (?, ?, ?, 'Prilika', 'Opis', now() + interval '10 days',
                    'ONLINE', 'https://example.org', ?, ?)
                """, id, organizerId, typeId, status, hidden);
        return id;
    }

    private UUID insertRequirement(UUID opportunityId, String label, String type, int maxCount, int position) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_requirements (id, opportunity_id, label, type, max_count, position)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, opportunityId, label, type, maxCount, position);
        return id;
    }

    private UUID insertApplication(UUID opportunityId, UUID artistId, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, opportunity_id, artist_id, status) VALUES (?, ?, ?, ?)",
                id, opportunityId, artistId, status);
        return id;
    }

    private UUID file(UUID ownerId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO stored_files (id, owner_id, purpose, original_name, content_type, size_bytes, storage_key)
                VALUES (?, ?, 'APPLICATION_ATTACHMENT', 'prilog.pdf', 'application/pdf', 1024, ?)
                """, id, ownerId, "prilozi/" + id);
        return id;
    }

    private UUID artwork(UUID artistId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO artworks (id, artist_id, title, year, technique, visibility)
                VALUES (?, ?, 'Djelo', 2024, 'Ulje', 'PRIVATE')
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

    private static String path(UUID opportunityId) {
        return PATH.formatted(opportunityId);
    }

    private void assertValidation(UUID opportunityId, String body, String field) throws Exception {
        mockMvc.perform(put(path(opportunityId)).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value(field));
    }
}
