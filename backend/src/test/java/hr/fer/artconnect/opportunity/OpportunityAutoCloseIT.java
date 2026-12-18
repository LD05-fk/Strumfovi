package hr.fer.artconnect.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.opportunity.service.OpportunityAutoCloseService;
import hr.fer.artconnect.support.IntegrationTestBase;
import hr.fer.artconnect.support.TestPrincipals;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class OpportunityAutoCloseIT extends IntegrationTestBase {
    private static final String PATH = "/api/v1/opportunities";

    @Autowired JdbcTemplate jdbc;
    @Autowired OpportunityAutoCloseService autoClose;
    @Autowired UserRepository users;
    @MockitoBean(name = "geocodingClock") Clock clock;

    private UUID organizer;
    private UUID typeId;
    private UUID artFieldId;
    private OffsetDateTime now;
    private OffsetDateTime created;

    @BeforeEach
    void setUp() {
        now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
        created = now.minusDays(14);
        when(clock.instant()).thenReturn(now.toInstant());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        organizer = loginAs("ORGANIZER");
        typeId = jdbc.queryForObject(
                "SELECT id FROM opportunity_types WHERE active = true LIMIT 1", UUID.class);
        artFieldId = jdbc.queryForObject(
                "SELECT id FROM art_fields WHERE active = true LIMIT 1", UUID.class);
    }

    @Test
    void automatskiZatvorenaPrilikaIspadaIzZadaneJavnePretrage() throws Exception {
        UUID expired = opportunity("OPEN", now.minusMinutes(1));

        assertThat(autoClose.closeExpired()).isEqualTo(1);
        assertThat(statusOf(expired)).isEqualTo("CLOSED");

        mockMvc.perform(get(PATH).with(anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mockMvc.perform(get(PATH).with(anonymous()).param("statuses", "CLOSED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains(expired.toString())));
    }

    @Test
    void automatskiZatvorenaPrilikaNeMozeSePonovnoOtvoritiNakonIsteklogRoka() throws Exception {
        UUID expired = opportunity("OPEN", now.minusMinutes(1));
        assertThat(autoClose.closeExpired()).isEqualTo(1);
        assertThat(statusOf(expired)).isEqualTo("CLOSED");

        mockMvc.perform(post(PATH + "/" + expired + "/status").with(withCsrf())
                        .contentType("application/json").content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DEADLINE_PASSED"));
        assertThat(statusOf(expired)).isEqualTo("CLOSED");
    }

    @Test
    void uredjeniRokOmogucujePonovnoOtvaranjeAutomatskiZatvorenePrilike() throws Exception {
        UUID expired = opportunity("OPEN", now.minusMinutes(1));
        assertThat(autoClose.closeExpired()).isEqualTo(1);

        mockMvc.perform(put(PATH + "/" + expired).with(withCsrf())
                        .contentType("application/json")
                        .content(opportunityInput("Produljeni rok", now.plusDays(10))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deadline").value(
                        now.plusDays(10).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)));

        mockMvc.perform(post(PATH + "/" + expired + "/status").with(withCsrf())
                        .contentType("application/json").content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void buduciRokOstajeOtvorenNakonAutomatskogZatvaranja() {
        UUID future = opportunity("OPEN", now.plusDays(1));

        assertThat(autoClose.closeExpired()).isZero();
        assertThat(statusOf(future)).isEqualTo("OPEN");
    }

    @Test
    void prilikaSPrijavomNeMozeSeObrisati() throws Exception {
        UUID opportunity = opportunity("OPEN", now.plusDays(1));
        UUID artist = loginAs("ARTIST");
        UUID application = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status)
                VALUES (?, ?, ?, 'SUBMITTED')
                """, application, opportunity, artist);

        loginAsExisting(organizer);
        mockMvc.perform(delete(PATH + "/" + opportunity).with(withCsrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("HAS_APPLICATIONS"));

        assertThat(opportunityCount(opportunity)).isEqualTo(1);
        assertThat(applicationCount(application)).isEqualTo(1);
    }

    @Test
    void arhiviranuPrilikuSPrijavomVidiSamoPrijavljeniUmjetnik() throws Exception {
        UUID opportunity = opportunity("CLOSED", now.plusDays(1));
        jdbc.update("UPDATE opportunities SET archived = true WHERE id = ?", opportunity);
        UUID artist = loginAs("ARTIST");
        UUID application = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status)
                VALUES (?, ?, ?, 'SUBMITTED')
                """, application, opportunity, artist);

        loginAsExisting(artist);
        mockMvc.perform(get(PATH + "/" + opportunity))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(get(PATH + "/" + opportunity).with(anonymous()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
    }

    private UUID opportunity(String status, OffsetDateTime deadline) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO opportunities (
                    id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, published_at, created_at, updated_at
                ) VALUES (?, ?, ?, 'Test prilika', 'Opis', ?, 'ONLINE',
                    'https://example.org', ?, ?, ?, ?)
                """, id, organizer, typeId, deadline, status, created, created, created);
        jdbc.update("INSERT INTO opportunity_art_fields (opportunity_id, art_field_id) VALUES (?, ?)",
                id, artFieldId);
        return id;
    }

    private String opportunityInput(String title, OffsetDateTime deadline) {
        return """
                {
                  "title": "%s",
                  "description": "Opis testne prilike",
                  "typeId": "%s",
                  "artFieldIds": ["%s"],
                  "deadline": "%s",
                  "location": {"type": "ONLINE", "onlineUrl": "https://example.org"}
                }
                """.formatted(title, typeId, artFieldId, deadline);
    }

    private String statusOf(UUID id) {
        return jdbc.queryForObject("SELECT status FROM opportunities WHERE id = ?", String.class, id);
    }

    private int opportunityCount(UUID id) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM opportunities WHERE id = ?", Integer.class, id);
    }

    private int applicationCount(UUID id) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM applications WHERE id = ?", Integer.class, id);
    }

    private void loginAsExisting(UUID id) {
        TestSecurityContextHolder.setAuthentication(
                TestPrincipals.authentication(users.findById(id).orElseThrow()));
    }
}
