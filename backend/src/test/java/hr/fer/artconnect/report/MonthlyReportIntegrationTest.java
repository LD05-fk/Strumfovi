package hr.fer.artconnect.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.report.domain.MonthlyReport;
import hr.fer.artconnect.report.domain.MonthlyReportRepository;
import hr.fer.artconnect.report.service.MonthlyReportJob;
import hr.fer.artconnect.report.service.MonthlyReportService;
import hr.fer.artconnect.support.IntegrationTestBase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;

class MonthlyReportIntegrationTest extends IntegrationTestBase {
    private static final String REPORTS = "/api/v1/admin/reports";
    private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1);
    private static final Instant GENERATED_AT = Instant.parse("2027-01-01T00:00:00Z");
    private static final OffsetDateTime START = OffsetDateTime.parse("2026-12-01T00:00:00+01:00");
    private static final OffsetDateTime END = OffsetDateTime.parse("2027-01-01T00:00:00+01:00");

    @Autowired private MonthlyReportService service;
    @Autowired private MonthlyReportRepository reports;
    @Autowired private JdbcTemplate jdbc;
    @Autowired @Qualifier("zagrebClock") private Clock clock;

    @Test
    void posaoRacunaSvihSestBrojkiIAzuriraIstiRedPriPonovnomIzracunu() {
        OffsetDateTime before = START.minusSeconds(1);
        UUID existingArtist = user("ARTIST", "ACTIVE", before);
        UUID newArtist = user("ARTIST", "ACTIVE", START);
        UUID blockedArtist = user("ARTIST", "BLOCKED", START.plusDays(2));
        UUID nextMonthArtist = user("ARTIST", "ACTIVE", END);
        user("ARTIST", "DELETED", START);
        user(null, "ONBOARDING", START);
        user("ARTIST", "INVITED", START);
        UUID organizer = user("ORGANIZER", "ACTIVE", START);

        UUID pastOpportunity = opportunity(organizer, "CLOSED", before, false, false);
        UUID newOpportunity = opportunity(organizer, "OPEN", START, true, false);
        opportunity(organizer, "CLOSED", START.plusDays(2), false, true);
        opportunity(organizer, "OPEN", END, false, false);
        opportunity(organizer, "PREPARATION", null, false, false);

        // Dopuna u prosincu ne mijenja datum prve predaje. Nova prijava nakon povlačenja ima novi red.
        application(pastOpportunity, existingArtist, "SUBMITTED", before, START.plusDays(2));
        application(newOpportunity, newArtist, "WITHDRAWN", START, START);
        application(newOpportunity, newArtist, "SUBMITTED", START.plusDays(1), START.plusDays(1));
        application(newOpportunity, nextMonthArtist, "SUBMITTED", END, END);

        // Fiksni sat određuje mjesec posla, a servis i baza ostaju iz zajedničkog konteksta testova.
        var job = new MonthlyReportJob(service, Clock.fixed(GENERATED_AT, ZoneOffset.UTC));
        Instant startedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        job.generatePreviousMonth();

        MonthlyReport report = reports.findByPeriodMonth(DECEMBER).orElseThrow();
        assertThat(report.getNewArtists()).isEqualTo(2);
        assertThat(report.getTotalArtists()).isEqualTo(3);
        assertThat(report.getNewOpportunities()).isEqualTo(2);
        assertThat(report.getTotalOpportunities()).isEqualTo(3);
        assertThat(report.getNewApplications()).isEqualTo(2);
        assertThat(report.getTotalApplications()).isEqualTo(3);
        assertThat(report.getGeneratedAt()).isBetween(startedAt, clock.instant());
        assertThat(report.getGeneratedBy()).isNull();

        // Ponovni izračun uzima trenutno stanje korisnika i sprema ga pod istim ID-jem.
        jdbc.update("UPDATE users SET status = 'DELETED' WHERE id = ?", blockedArtist);
        job.generatePreviousMonth();

        assertThat(reports.count()).isEqualTo(1);
        MonthlyReport updated = reports.findById(report.getId()).orElseThrow();
        assertThat(updated.getNewArtists()).isEqualTo(1);
        assertThat(updated.getTotalArtists()).isEqualTo(2);
        assertThat(updated.getGeneratedAt()).isAfter(report.getGeneratedAt());
    }

    @Test
    void administratorVidiSpremljeneIzvjestajeOdNajnovijegIStranicenje() throws Exception {
        UUID admin = loginAs("ADMIN");
        saveReport(DECEMBER.minusMonths(1), admin);
        UUID newest = saveReport(DECEMBER, null);
        saveReport(DECEMBER.minusMonths(2), null);

        mockMvc.perform(get(REPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].periodMonth").value("2026-12"))
                .andExpect(jsonPath("$.data[1].periodMonth").value("2026-11"))
                .andExpect(jsonPath("$.data[2].periodMonth").value("2026-10"))
                .andExpect(jsonPath("$.data[0].id").value(newest.toString()))
                .andExpect(jsonPath("$.data[0].newArtists").value(1))
                .andExpect(jsonPath("$.data[0].totalArtists").value(2))
                .andExpect(jsonPath("$.data[0].newOpportunities").value(3))
                .andExpect(jsonPath("$.data[0].totalOpportunities").value(4))
                .andExpect(jsonPath("$.data[0].newApplications").value(5))
                .andExpect(jsonPath("$.data[0].totalApplications").value(6))
                .andExpect(jsonPath("$.data[0].generatedAt").value(GENERATED_AT.toString()))
                .andExpect(jsonPath("$.data[0].automatic").value(true))
                .andExpect(jsonPath("$.data[1].automatic").value(false))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.pageSize").value(20));

        mockMvc.perform(get(REPORTS).param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].periodMonth").value("2026-12"))
                .andExpect(jsonPath("$.meta.total").value(3));
    }

    @Test
    void vracaPrazanPopisIOdbijaNeispravnuVelicinuStranice() throws Exception {
        loginAs("ADMIN");

        mockMvc.perform(get(REPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.meta.total").value(0));

        mockMvc.perform(get(REPORTS).param("pageSize", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void traziPrijavu() throws Exception {
        mockMvc.perform(get(REPORTS))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ARTIST", "ORGANIZER"})
    void odbijaKorisnikaBezAdministratorskeUloge(String role) throws Exception {
        loginAs(role);

        mockMvc.perform(get(REPORTS))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    private UUID saveReport(LocalDate periodMonth, UUID generatedBy) {
        return reports.saveAndFlush(new MonthlyReport(periodMonth, 1, 2, 3, 4, 5, 6, GENERATED_AT, generatedBy)).getId();
    }

    private UUID user(String role, String status, OffsetDateTime createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval, created_at)
                VALUES (?, ?, 'Test korisnik', ?, ?, ?, ?)
                """, id, id + "@artconnect.test", role, status, "ORGANIZER".equals(role) ? "APPROVED" : null, createdAt);
        return id;
    }

    private UUID opportunity(UUID organizer, String status, OffsetDateTime publishedAt, boolean hidden, boolean archived) {
        UUID id = UUID.randomUUID();
        UUID type = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, published_at, hidden_by_admin, archived, created_at)
                VALUES (?, ?, ?, 'Prilika', 'Opis', ?, 'ONLINE', 'https://example.org', ?, ?, ?, ?, ?)
                """, id, organizer, type, END.plusDays(7), status, publishedAt, hidden, archived, START.minusDays(7));
        return id;
    }

    private void application(UUID opportunity, UUID artist, String status, OffsetDateTime createdAt,
            OffsetDateTime submittedAt) {
        jdbc.update("""
                INSERT INTO applications (id, opportunity_id, artist_id, status, created_at, submitted_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), opportunity, artist, status, createdAt, submittedAt);
    }
}
