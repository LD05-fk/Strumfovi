package hr.fer.artconnect.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import hr.fer.artconnect.report.domain.MonthlyReport;
import hr.fer.artconnect.report.domain.MonthlyReportRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class MonthlyReportRepositoryTest extends IntegrationTestBase {
    private static final LocalDate DECEMBER = LocalDate.of(2026, 12, 1);
    private static final Instant GENERATED_AT = Instant.parse("2027-01-01T00:00:00Z");

    @Autowired private MonthlyReportRepository reports;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void spremaIDohvacaSvePodatkeIzvjestaja() {
        UUID adminId = loginAs("ADMIN");
        UUID id = reports.saveAndFlush(reportFor(DECEMBER, adminId)).getId();

        MonthlyReport report = reports.findById(id).orElseThrow();
        assertThat(report.getId().version()).isEqualTo(4);
        assertThat(report.getPeriodMonth()).isEqualTo(DECEMBER);
        assertThat(report.getNewArtists()).isEqualTo(12);
        assertThat(report.getTotalArtists()).isEqualTo(150);
        assertThat(report.getNewOpportunities()).isEqualTo(8);
        assertThat(report.getTotalOpportunities()).isEqualTo(75);
        assertThat(report.getNewApplications()).isEqualTo(40);
        assertThat(report.getTotalApplications()).isEqualTo(200);
        assertThat(report.getGeneratedAt()).isEqualTo(GENERATED_AT);
        assertThat(report.getGeneratedBy()).isEqualTo(adminId);

        // Izravni upis provjerava da baza sama postavlja vrijeme i dopušta automatski izvještaj.
        UUID automaticId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO monthly_reports (id, period_month, new_artists, total_artists,
                    new_opportunities, total_opportunities, new_applications, total_applications)
                VALUES (?, ?, 0, 0, 0, 0, 0, 0)
                """, automaticId, DECEMBER.minusMonths(1));

        MonthlyReport automatic = reports.findById(automaticId).orElseThrow();
        assertThat(automatic.getGeneratedAt()).isNotNull();
        assertThat(automatic.getGeneratedBy()).isNull();
    }

    // saveAndFlush šalje zapis u PostgreSQL pa provjeravamo ograničenja iz migracije.
    @Test
    void odbijaDrugiIzvjestajZaIstiMjesec() {
        reports.saveAndFlush(reportFor(DECEMBER, null));

        assertThatThrownBy(() -> reports.saveAndFlush(reportFor(DECEMBER, null)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_monthly_reports_period_month");
    }

    @Test
    void odbijaDatumKojiNijePrviDanUMjesecu() {
        assertThatThrownBy(() -> reports.saveAndFlush(reportFor(DECEMBER.withDayOfMonth(15), null)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_monthly_reports_first_day");
    }

    @Test
    void odbijaIdKorisnikaKojiNePostoji() {
        assertThatThrownBy(() -> reports.saveAndFlush(reportFor(DECEMBER, UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_monthly_reports_generated_by");
    }

    private MonthlyReport reportFor(LocalDate periodMonth, UUID generatedBy) {
        return new MonthlyReport(periodMonth, 12, 150, 8, 75, 40, 200, GENERATED_AT, generatedBy);
    }
}
