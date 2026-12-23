package hr.fer.artconnect.report;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.report.domain.MonthlyReport;
import hr.fer.artconnect.report.web.MonthlyReportResponse;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class MonthlyReportResponseTest {
    @Test
    void saljeMjesecBezDana() {
        var report = new MonthlyReport(LocalDate.of(2026, 12, 1), 0, 0, 0, 0, 0, 0, Instant.EPOCH, null);

        assertThat(MonthlyReportResponse.from(report).periodMonth()).isEqualTo("2026-12");
    }
}
