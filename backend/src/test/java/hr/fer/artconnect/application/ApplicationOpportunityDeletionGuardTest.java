package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.service.ApplicationOpportunityDeletionGuard;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ApplicationOpportunityDeletionGuardTest {
    private static final UUID OPPORTUNITY_ID = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ApplicationOpportunityDeletionGuard guard = new ApplicationOpportunityDeletionGuard(applications);
    private final Opportunity opportunity = Opportunity.create(null, null, Set.of(), "Prilika", "Opis",
            NOW.plusDays(1), null, null, Location.online("https://example.org"), null, null, NOW);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(opportunity, "id", OPPORTUNITY_ID);
    }

    @Test
    void prilikaSIjednomPrijavomSeNeBrise() {
        // existsByOpportunity_Id ne filtrira status, pa ovo vrijedi i za samo povučene prijave.
        when(applications.existsByOpportunity_Id(OPPORTUNITY_ID)).thenReturn(true);

        assertThatThrownBy(() -> guard.ensureDeletable(opportunity))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getCode()).isEqualTo(ErrorCode.HAS_APPLICATIONS);
                    assertThat(error.getMessage()).contains("arhivirati");
                });
    }

    @Test
    void prilikaBezPrijavaSeSmijeObrisati() {
        when(applications.existsByOpportunity_Id(OPPORTUNITY_ID)).thenReturn(false);

        assertThatCode(() -> guard.ensureDeletable(opportunity)).doesNotThrowAnyException();
    }
}
