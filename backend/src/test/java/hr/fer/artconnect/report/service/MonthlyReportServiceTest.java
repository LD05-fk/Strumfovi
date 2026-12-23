package hr.fer.artconnect.report.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.report.domain.MonthlyReport;
import hr.fer.artconnect.report.domain.MonthlyReportRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MonthlyReportServiceTest {
    @Mock MonthlyReportRepository reports;

    @ParameterizedTest
    @CsvSource({
        "2026-12, 2026-11-30T23:00:00Z, 2026-12-31T23:00:00Z",
        "2027-03, 2027-02-28T23:00:00Z, 2027-03-31T22:00:00Z"
    })
    void koristiZagrebackeGraniceMjeseca(String period, Instant start, Instant end) {
        LocalDate periodMonth = LocalDate.parse(period + "-01");
        Clock clock = Clock.fixed(end.plusSeconds(3600), ZoneOffset.UTC);
        var service = new MonthlyReportService(reports, clock);
        when(reports.findByPeriodMonth(periodMonth)).thenReturn(Optional.of(
                new MonthlyReport(periodMonth, 0, 0, 0, 0, 0, 0, clock.instant(), null)));

        service.generate(YearMonth.parse(period));

        // U ožujku početak i kraj imaju različit pomak od UTC-a zbog promjene sata.
        verify(reports).upsertAutomaticReport(any(UUID.class), eq(periodMonth), eq(start), eq(end), eq(clock.instant()));
    }
}
