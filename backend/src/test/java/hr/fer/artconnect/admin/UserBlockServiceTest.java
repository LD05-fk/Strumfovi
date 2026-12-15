package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.admin.service.UserBlockService;
import hr.fer.artconnect.auth.domain.OrganizerProfileRepository;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class UserBlockServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00+01:00");
    private final UUID userId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();
    private final UserRepository users = mock(UserRepository.class);
    private final OrganizerProfileRepository profiles = mock(OrganizerProfileRepository.class);
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final UserBlockService service = new UserBlockService(users, profiles, opportunities,
            Clock.fixed(NOW.toInstant(), NOW.getOffset()));

    @Test
    void blokiranjeOrganizatoraBiljeziVrijemeIZatvaraOtvorenuPriliku() {
        var organizer = TestUsers.user(userId, null, "org@example.test", UserRole.ORGANIZER, UserStatus.ACTIVE);
        var opportunity = Opportunity.create(organizer, null, Set.of(), "Izložba", "Opis", NOW.plusDays(2),
                null, null, Location.online("https://example.test"), null, null, NOW.minusDays(1));
        opportunity.changeStatus(OpportunityStatus.OPEN, NOW.minusHours(1));
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(organizer));
        when(opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN)).thenReturn(List.of(opportunity));

        assertThat(service.block(userId, adminId).status()).isEqualTo(UserStatus.BLOCKED);
        assertThat(organizer.getBlockedAt()).isEqualTo(NOW);
        assertThat(opportunity.getStatus()).isEqualTo(OpportunityStatus.CLOSED);
        assertThat(opportunity.getUpdatedAt()).isEqualTo(NOW);
        assertThat(opportunity.getPublishedAt()).isEqualTo(NOW.minusHours(1));
    }

    @Test
    void korisnikBezUlogeNakonOdblokiranjaNastavljaOnboarding() {
        var user = TestUsers.user(userId, null, "novi@example.test", null, UserStatus.ONBOARDING);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));

        assertThat(service.block(userId, adminId).status()).isEqualTo(UserStatus.BLOCKED);
        assertThat(service.unblock(userId).status()).isEqualTo(UserStatus.ONBOARDING);
        assertThat(user.getBlockedAt()).isNull();
        verifyNoInteractions(opportunities);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"INVITED", "BLOCKED", "DELETED"})
    void odbijaBlokiranjeIzNedopustenihStatusa(UserStatus status) {
        var user = TestUsers.user(userId, null, "korisnik@example.test", UserRole.ARTIST, status);
        when(users.findByIdForUpdate(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.block(userId, adminId)).isInstanceOfSatisfying(ApiException.class,
                error -> assertThat(error.getCode()).isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
        assertThat(user.getStatus()).isEqualTo(status);
    }
}
