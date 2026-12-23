package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.admin.service.UserRoleChangeService;
import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.artist.domain.ArtistProfileRepository;
import hr.fer.artconnect.auth.domain.OrganizerApproval;
import hr.fer.artconnect.auth.domain.OrganizerProfileRepository;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class UserRoleChangeServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00+01:00");
    private final UUID userId = UUID.randomUUID();
    private final UserRepository users = mock(UserRepository.class);
    private final OrganizerProfileRepository organizerProfiles = mock(OrganizerProfileRepository.class);
    private final ArtistProfileRepository artistProfiles = mock(ArtistProfileRepository.class);
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ApplicationStatusHistoryRepository history = mock(ApplicationStatusHistoryRepository.class);
    private final UserRoleChangeService service = new UserRoleChangeService(users, organizerProfiles, artistProfiles,
            opportunities, applications, history, Clock.fixed(NOW.toInstant(), NOW.getOffset()));

    @BeforeEach
    void setUp() {
        when(users.findActiveAdministratorsForUpdate()).thenReturn(List.of());
        when(users.findByIdForUpdate(userId)).thenAnswer(invocation -> Optional.of(user));
        when(organizerProfiles.findById(userId)).thenReturn(Optional.empty());
    }

    private User user;

    @Test
    void odlazakOrganizatoraZatvaraSamoOtvorenePrilikeIBriseOdobrenje() {
        user = TestUsers.user(userId, null, "org@example.test", UserRole.ORGANIZER, UserStatus.ACTIVE);
        Opportunity open = mock(Opportunity.class);
        when(opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN)).thenReturn(List.of(open));

        var result = service.changeRole(userId, UserRole.ARTIST);

        assertThat(result.role()).isEqualTo(UserRole.ARTIST);
        assertThat(user.getOrganizerApproval()).isNull();
        verify(open).changeStatus(OpportunityStatus.CLOSED, NOW);
        verify(applications, never()).findByArtistIdAndStatusInForUpdate(any(), any());
    }

    @Test
    void odlazakUmjetnikaPovlaciNeodlucenePrijaveISpremaSistemskiZapis() {
        user = TestUsers.user(userId, null, "artist@example.test", UserRole.ARTIST, UserStatus.ACTIVE);
        Application submitted = application(ApplicationStatus.SUBMITTED);
        Application underReview = application(ApplicationStatus.UNDER_REVIEW);
        Application needsInfo = application(ApplicationStatus.NEEDS_INFO);
        when(applications.findByArtistIdAndStatusInForUpdate(eq(userId), any()))
                .thenReturn(List.of(submitted, underReview, needsInfo));

        var result = service.changeRole(userId, UserRole.ORGANIZER);

        assertThat(result.role()).isEqualTo(UserRole.ORGANIZER);
        assertThat(user.getOrganizerApproval()).isEqualTo(OrganizerApproval.PENDING);
        for (Application application : List.of(submitted, underReview, needsInfo)) {
            verify(application).changeStatus(ApplicationStatus.WITHDRAWN,
                    "Prijava je povučena zbog promjene uloge korisnika.");
        }
        ArgumentCaptor<ApplicationStatusHistory> historyCaptor =
                ArgumentCaptor.forClass(ApplicationStatusHistory.class);
        verify(history, org.mockito.Mockito.times(3)).save(historyCaptor.capture());
        assertThat(historyCaptor.getAllValues()).allSatisfy(entry -> {
            assertThat(entry.getToStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            assertThat(entry.getChangedBy()).isNull();
            assertThat(entry.getMessage()).isEqualTo("Prijava je povučena zbog promjene uloge korisnika.");
        });
        assertThat(historyCaptor.getAllValues()).extracting(ApplicationStatusHistory::getFromStatus)
                .containsExactly(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW,
                        ApplicationStatus.NEEDS_INFO);
    }

    @Test
    void odbijaIstuUloguBezPromjenePodataka() {
        user = TestUsers.user(userId, null, "artist@example.test", UserRole.ARTIST, UserStatus.ACTIVE);

        assertThatThrownBy(() -> service.changeRole(userId, UserRole.ARTIST))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.SAME_ROLE));
        assertThat(user.getRole()).isEqualTo(UserRole.ARTIST);
        verifyNoInteractions(opportunities, applications, history, organizerProfiles, artistProfiles);
    }

    @Test
    void odbijaPromjenuUlogeJedinogAktivnogAdministratora() {
        user = TestUsers.user(userId, null, "admin@example.test", UserRole.ADMIN, UserStatus.ACTIVE);
        when(users.findActiveAdministratorsForUpdate()).thenReturn(List.of(user));

        assertThatThrownBy(() -> service.changeRole(userId, UserRole.ARTIST))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.LAST_ADMIN));
        assertThat(user.getRole()).isEqualTo(UserRole.ADMIN);
        verifyNoInteractions(opportunities, applications, history, organizerProfiles, artistProfiles);
    }

    @ParameterizedTest
    @EnumSource(value = UserStatus.class, names = {"INVITED", "ONBOARDING", "DELETED"})
    void odbijaKorisnikeIzNedopustenogStatusa(UserStatus status) {
        user = TestUsers.user(userId, null, "user@example.test", UserRole.ARTIST, status);

        assertThatThrownBy(() -> service.changeRole(userId, UserRole.ORGANIZER))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
        assertThat(user.getRole()).isEqualTo(UserRole.ARTIST);
        verifyNoInteractions(opportunities, applications, history);
    }

    private Application application(ApplicationStatus status) {
        Application application = mock(Application.class);
        when(application.getStatus()).thenReturn(status);
        return application;
    }
}
