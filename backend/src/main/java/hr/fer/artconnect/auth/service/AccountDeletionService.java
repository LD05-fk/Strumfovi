package hr.fer.artconnect.auth.service;

import hr.fer.artconnect.artist.domain.ArtistProfileRepository;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.OrganizerProfileRepository;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.file.service.FileStorageService;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountDeletionService {
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository users;
    private final ParticipationRepository participations;
    private final ArtworkRepository artworks;
    private final ArtistProfileRepository artistProfiles;
    private final OrganizerProfileRepository organizerProfiles;
    private final OpportunityRepository opportunities;
    private final StoredFileRepository storedFiles;
    private final FileStorageService fileStorage;
    private final Clock clock;

    public AccountDeletionService(CurrentUserProvider currentUserProvider, UserRepository users,
            ParticipationRepository participations, ArtworkRepository artworks,
            ArtistProfileRepository artistProfiles, OrganizerProfileRepository organizerProfiles,
            OpportunityRepository opportunities, StoredFileRepository storedFiles,
            FileStorageService fileStorage, @Qualifier("zagrebClock") Clock clock) {
        this.currentUserProvider = currentUserProvider;
        this.users = users;
        this.participations = participations;
        this.artworks = artworks;
        this.artistProfiles = artistProfiles;
        this.organizerProfiles = organizerProfiles;
        this.opportunities = opportunities;
        this.storedFiles = storedFiles;
        this.fileStorage = fileStorage;
        this.clock = clock;
    }

    @Transactional
    public void deleteCurrentUser() {
        // Isti redoslijed zaključavanja kao kod promjene uloge, da ne ostanemo bez administratora.
        int activeAdmins = users.findActiveAdministratorsForUpdate().size();
        User user = currentUserProvider.getCurrentUserForUpdate();
        if (user.getRole() == UserRole.ADMIN && activeAdmins <= 1) {
            throw new ApiException(ErrorCode.LAST_ADMIN,
                    "Račun jedinog aktivnog administratora nije moguće obrisati.");
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        deleteContent(user.getId(), now);
        user.anonymize(now);
    }

    // Ne ovisi o trenutačnoj ulozi: nakon promjene uloge korisniku ostaju profil i sadržaj prijašnje uloge.
    private void deleteContent(UUID userId, OffsetDateTime now) {
        opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN)
                .forEach(opportunity -> opportunity.changeStatus(OpportunityStatus.CLOSED, now));

        // Slike djela, izložbe, poveznice i područja profila briše baza kaskadno.
        participations.deleteAllByArtistId(userId);
        artworks.deleteAllByArtistId(userId);
        artistProfiles.deleteById(userId);
        organizerProfiles.deleteById(userId);
        // Datoteke nestaju s diska tek nakon commita.
        storedFiles.findAllByOwner_Id(userId).forEach(fileStorage::delete);
    }
}
