package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import hr.fer.artconnect.application.service.ApplicationSubmissionService;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.domain.OpportunityType;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.support.TestUsers;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ApplicationSubmissionRulesTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-10-26T10:00:00Z");

    @Test
    void otvorenaPrilikaPrijeRokaBezAktivnePrijavePrihvacaPredaju() {
        assertThatCode(() -> ApplicationSubmissionService.ensureCanApply(opportunity(OpportunityStatus.OPEN,
                NOW.plusSeconds(1)), NOW, false)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(value = OpportunityStatus.class, names = "OPEN", mode = EnumSource.Mode.EXCLUDE)
    void prilikaKojaNijeOtvorenaVracaOpportunityNotOpen(OpportunityStatus status) {
        // Status se provjerava prije roka i postojeće prijave.
        assertCode(opportunity(status, NOW.minusDays(1)), true, ErrorCode.OPPORTUNITY_NOT_OPEN);
    }

    @Test
    void otvorenaPrilikaSProslimRokomVracaDeadlinePassed() {
        assertCode(opportunity(OpportunityStatus.OPEN, NOW.minusSeconds(1)), true, ErrorCode.DEADLINE_PASSED);
        assertCode(opportunity(OpportunityStatus.OPEN, NOW), false, ErrorCode.DEADLINE_PASSED);
    }

    @Test
    void aktivnaPrijavaVracaAlreadyApplied() {
        assertCode(opportunity(OpportunityStatus.OPEN, NOW.plusDays(1)), true, ErrorCode.ALREADY_APPLIED);
    }

    private static void assertCode(Opportunity opportunity, boolean hasActiveApplication, ErrorCode code) {
        assertThatThrownBy(() -> ApplicationSubmissionService.ensureCanApply(opportunity, NOW, hasActiveApplication))
                .isInstanceOfSatisfying(ApiException.class, error -> assertThat(error.getCode()).isEqualTo(code));
    }

    private static Opportunity opportunity(OpportunityStatus status, OffsetDateTime deadline) {
        var organizer = TestUsers.user(UUID.randomUUID(), "google", "org@test.hr", UserRole.ORGANIZER,
                UserStatus.ACTIVE);
        var opportunity = Opportunity.create(organizer, new OpportunityType(), Set.of(), "Naslov", "Opis",
                deadline, null, null, Location.online("https://example.org"), null, null, NOW.minusDays(5));
        opportunity.changeStatus(status, NOW.minusDays(5));
        return opportunity;
    }
}
