package hr.fer.artconnect.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MonthlyReportJobTest {
    @Mock MonthlyReportService service;

    @ParameterizedTest
    @CsvSource({"2027-01-01T00:30:00Z, 2026-12", "2027-04-30T22:30:00Z, 2027-04"})
    void prethodniMjesecRacunaPoZagrebu(Instant now, String expectedMonth) {
        var job = new MonthlyReportJob(service, Clock.fixed(now, ZoneOffset.UTC));

        assertThat(job.previousMonth()).isEqualTo(YearMonth.parse(expectedMonth));
    }

    @Test
    void greskaPriGeneriranjuNeIzlaziIzPosla() {
        var job = new MonthlyReportJob(service, Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC));
        YearMonth december = YearMonth.of(2026, 12);
        when(service.generate(december)).thenThrow(new IllegalStateException("Baza nedostupna"));

        assertThatCode(job::generatePreviousMonth).doesNotThrowAnyException();
        verify(service).generate(december);
    }
}
