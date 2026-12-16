package hr.fer.artconnect.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.service.OpportunityAutoCloseService;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Usporedbu roka sa "sada" radi SQL naredba, nju na pravoj bazi pokriva
 * {@link OpportunityAutoCloseIntegrationTest}. Ovdje se provjerava da je "sada" trenutak iz lažnog sata,
 * a ne sistemsko vrijeme, te što posao vraća i zapisuje.
 */
@ExtendWith(OutputCaptureExtension.class)
class OpportunityAutoCloseServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final OpportunityAutoCloseService service = new OpportunityAutoCloseService(opportunities,
            Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));

    @Test
    void zatvaraPremaTrenutkuLaznogSataIZapisujeBrojZatvorenih(CapturedOutput output) {
        // Mock odgovara samo na točan trenutak sata, drugo vrijeme dalo bi 0 zatvorenih.
        when(opportunities.closeExpired(NOW)).thenReturn(2);

        assertThat(service.closeExpired()).isEqualTo(2);
        assertThat(output).contains("INFO").contains("Automatski zatvoreno 2 prilika");
    }

    @Test
    void bezIsteklihPrilikaNistaNeZapisuje(CapturedOutput output) {
        when(opportunities.closeExpired(NOW)).thenReturn(0);

        assertThat(service.closeExpired()).isZero();
        assertThat(output).doesNotContain("Automatski zatvoreno");
    }
}
