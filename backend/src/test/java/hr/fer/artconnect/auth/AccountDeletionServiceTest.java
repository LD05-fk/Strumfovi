package hr.fer.artconnect.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.artist.domain.ArtistProfileRepository;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.auth.domain.OrganizerProfileRepository;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.auth.service.AccountDeletionService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.file.service.FileStorageService;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountDeletionServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-27T10:00:00+01:00");
    private final UUID userId = UUID.randomUUID();
    private final CurrentUserProvider currentUserProvider = mock(CurrentUserProvider.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ParticipationRepository participations = mock(ParticipationRepository.class);
    private final ArtworkRepository artworks = mock(ArtworkRepository.class);
    private final ArtistProfileRepository artistProfiles = mock(ArtistProfileRepository.class);
    private final OrganizerProfileRepository organizerProfiles = mock(OrganizerProfileRepository.class);
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final StoredFileRepository storedFiles = mock(StoredFileRepository.class);
    private final FileStorageService fileStorage = mock(FileStorageService.class);
    private final AccountDeletionService service = new AccountDeletionService(currentUserProvider, users,
            participations, artworks, artistProfiles, organizerProfiles, opportunities, storedFiles, fileStorage,
            Clock.fixed(NOW.toInstant(), NOW.getOffset()));

    @Test
    void umjetnikuBriseSadrzajIDatotekeTeAnonimiziraRacun() {
        User artist = currentUser(UserRole.ARTIST);
        StoredFile file = mock(StoredFile.class);
        when(storedFiles.findAllByOwner_Id(userId)).thenReturn(List.of(file));

        service.deleteCurrentUser();

        verify(participations).deleteAllByArtistId(userId);
        verify(artworks).deleteAllByArtistId(userId);
        verify(artistProfiles).deleteById(userId);
        // delete() briše datoteku s diska nakon commita (FileStorageServiceTest), za razliku od deleteNow().
        verify(fileStorage).delete(file);
        assertAnonymized(artist, UserRole.ARTIST);
    }

    @Test
    void organizatoruZatvaraOtvorenePrilikeIBriseProfil() {
        User organizer = currentUser(UserRole.ORGANIZER);
        Opportunity open = mock(Opportunity.class);
        when(opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN)).thenReturn(List.of(open));

        service.deleteCurrentUser();

        verify(open).changeStatus(OpportunityStatus.CLOSED, NOW);
        verify(organizerProfiles).deleteById(userId);
        assertAnonymized(organizer, UserRole.ORGANIZER);
    }

    @Test
    void administratoraBriseSamoAkoPostojiDrugiAktivni() {
        User admin = currentUser(UserRole.ADMIN);
        when(users.findActiveAdministratorsForUpdate()).thenReturn(List.of(admin));

        assertThatThrownBy(service::deleteCurrentUser)
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.LAST_ADMIN));
        assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verifyNoInteractions(participations, artworks, artistProfiles, organizerProfiles, opportunities, storedFiles);

        when(users.findActiveAdministratorsForUpdate()).thenReturn(List.of(admin, mock(User.class)));
        service.deleteCurrentUser();
        assertAnonymized(admin, UserRole.ADMIN);
    }

    private User currentUser(UserRole role) {
        User user = TestUsers.user(userId, "google-sub", "korisnik@example.test", role, UserStatus.ACTIVE);
        when(currentUserProvider.getCurrentUserForUpdate()).thenReturn(user);
        return user;
    }

    private static void assertAnonymized(User user, UserRole role) {
        assertThat(user.getDisplayName()).isEqualTo("Obrisani korisnik");
        assertThat(user.getEmail()).isNull();
        assertThat(user.getGoogleSub()).isNull();
        assertThat(user.getAvatarUrl()).isNull();
        assertThat(user.getStatus()).isEqualTo(UserStatus.DELETED);
        assertThat(user.getDeletedAt()).isEqualTo(NOW);
        assertThat(user.getRole()).isEqualTo(role);
    }
}
