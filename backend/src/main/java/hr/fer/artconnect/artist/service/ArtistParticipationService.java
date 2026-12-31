package hr.fer.artconnect.artist.service;

import hr.fer.artconnect.artist.web.ArtistPublicProfileDto.Participation;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.opportunity.web.CatalogRef;
import hr.fer.artconnect.opportunity.web.OrganizerSummary;
import hr.fer.artconnect.result.domain.ArtistParticipationRow;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sudjelovanja na javnom profilu umjetnika, nastala objavom rezultata prilika. */
@Service
public class ArtistParticipationService {
    private static final String DELETED_USER_NAME = "Obrisani korisnik";

    // Noviji događaji prvi, prilike bez datuma na kraju, a unutar istog datuma novije sudjelovanje prvo.
    static final Comparator<ArtistParticipationRow> ORDER = Comparator
            .comparing(ArtistParticipationRow::eventStart, Comparator.nullsLast(Comparator.<OffsetDateTime>reverseOrder()))
            .thenComparing(ArtistParticipationRow::createdAt, Comparator.reverseOrder());

    private final ParticipationRepository participations;

    public ArtistParticipationService(ParticipationRepository participations) {
        this.participations = participations;
    }

    @Transactional(readOnly = true)
    public List<Participation> getForArtist(UUID artistId) {
        return participations.findVisibleByArtistId(artistId).stream()
                .sorted(ORDER)
                .map(ArtistParticipationService::toDto)
                .toList();
    }

    private static Participation toDto(ArtistParticipationRow row) {
        String organizerName = row.organizerStatus() == UserStatus.DELETED
                ? DELETED_USER_NAME : row.organizerDisplayName();
        return new Participation(
                row.opportunityId(),
                row.opportunityTitle(),
                new CatalogRef(row.typeId(), row.typeCode(), row.typeName()),
                new OrganizerSummary(row.organizerId(), organizerName, row.organizationName()),
                row.eventStart(),
                row.rank() == null ? null : row.rank().intValue());
    }
}
