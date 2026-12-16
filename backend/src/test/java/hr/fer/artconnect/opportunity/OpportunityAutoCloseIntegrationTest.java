package hr.fer.artconnect.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.service.OpportunityAutoCloseService;
import hr.fer.artconnect.support.IntegrationTestBase;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** U profilu test pozadinski posao je isključen, pa test sam poziva {@code closeExpired()}. */
class OpportunityAutoCloseIntegrationTest extends IntegrationTestBase {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final OffsetDateTime CREATED = OffsetDateTime.parse("2026-12-01T08:00:00Z");

    @Autowired OpportunityAutoCloseService autoClose;
    @Autowired JdbcTemplate jdbc;
    @Autowired NamedParameterJdbcTemplate namedJdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean(name = "geocodingClock") Clock clock;
    private UUID organizer;

    @BeforeEach
    void fixedClockAndOrganizer() {
        when(clock.instant()).thenReturn(NOW.toInstant());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        organizer = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, display_name, role, status, organizer_approval)
                VALUES (?, ?, 'Organizator', 'ORGANIZER', 'ACTIVE', 'APPROVED')
                """, organizer, organizer + "@artconnect.test");
    }

    @Test
    void zatvaraSamoOtvorenePrilikeKojimaJeRokIstekao() {
        UUID minuteAgo = opportunity("OPEN", NOW.minusMinutes(1));
        UUID exactlyNow = opportunity("OPEN", NOW);
        UUID inMinute = opportunity("OPEN", NOW.plusMinutes(1));
        UUID preparation = opportunity("PREPARATION", NOW.minusDays(1));
        UUID closed = opportunity("CLOSED", NOW.minusDays(1));
        UUID selection = opportunity("SELECTION", NOW.minusDays(1));

        assertThat(autoClose.closeExpired()).isEqualTo(2);

        // Rok jednak trenutku već je istekao, kao i kod ručnog ponovnog otvaranja.
        assertClosedNow(minuteAgo);
        assertClosedNow(exactlyNow);
        assertUnchanged(inMinute, "OPEN");
        assertUnchanged(preparation, "PREPARATION");
        assertUnchanged(closed, "CLOSED");
        assertUnchanged(selection, "SELECTION");

        // Ponovljeno pokretanje nema što zatvoriti.
        assertThat(autoClose.closeExpired()).isZero();
    }

    @Test
    void naredbaZatvaranjaKoristiDjelomicniIndeksOtvorenihPrilika() {
        // Ispitni skup je premalen da planer sam odbaci sekvencijalni prolaz, pa se on isključuje.
        // SET LOCAL i EXPLAIN moraju ići istom vezom, zato su u jednoj transakciji.
        String plan = new TransactionTemplate(transactionManager).execute(status -> {
            jdbc.execute("SET LOCAL enable_seqscan = off");
            return String.join("\n", namedJdbc.queryForList("EXPLAIN " + OpportunityRepository.CLOSE_EXPIRED_SQL,
                    Map.of("now", NOW), String.class));
        });

        assertThat(plan).contains("ix_opp_open_deadline");
    }

    private UUID opportunity(String status, OffsetDateTime deadline) {
        UUID id = UUID.randomUUID();
        UUID typeId = jdbc.queryForObject("SELECT id FROM opportunity_types ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO opportunities (
                    id, organizer_id, type_id, title, description, deadline,
                    location_type, online_url, status, created_at, updated_at
                ) VALUES (?, ?, ?, 'Prilika', 'Opis', ?, 'ONLINE', 'https://example.org', ?, ?, ?)
                """, id, organizer, typeId, deadline, status, CREATED, CREATED);
        return id;
    }

    private void assertClosedNow(UUID id) {
        assertThat(field(id, "status", String.class)).isEqualTo("CLOSED");
        assertThat(field(id, "updated_at", OffsetDateTime.class)).isAtSameInstantAs(NOW);
    }

    private void assertUnchanged(UUID id, String status) {
        assertThat(field(id, "status", String.class)).isEqualTo(status);
        assertThat(field(id, "updated_at", OffsetDateTime.class)).isAtSameInstantAs(CREATED);
    }

    private <T> T field(UUID id, String column, Class<T> type) {
        return jdbc.queryForObject("SELECT " + column + " FROM opportunities WHERE id = ?", type, id);
    }
}
