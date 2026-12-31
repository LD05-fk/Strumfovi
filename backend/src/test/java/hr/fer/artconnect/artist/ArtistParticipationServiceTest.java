package hr.fer.artconnect.artist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.artist.service.ArtistParticipationService;
import hr.fer.artconnect.artist.web.ArtistPublicProfileDto.Participation;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.result.domain.ArtistParticipationRow;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ArtistParticipationServiceTest {
    private static final UUID ARTIST_ID = UUID.randomUUID();

    @Mock
    ParticipationRepository participations;

    @Test
    void poredakJeEventStartSilaznoBezDatumaNaKrajuPaCreatedAtSilazno() {
        when(participations.findVisibleByArtistId(ARTIST_ID)).thenReturn(List.of(
                row("bez datuma, starije", null, "2026-01-01T10:00:00Z", UserStatus.ACTIVE),
                row("2025", "2025-06-01T18:00:00Z", "2026-01-01T10:00:00Z", UserStatus.ACTIVE),
                row("bez datuma, novije", null, "2026-02-01T10:00:00Z", UserStatus.ACTIVE),
                row("2027", "2027-03-05T18:00:00Z", "2026-01-01T10:00:00Z", UserStatus.ACTIVE),
                row("2026, starije", "2026-11-20T18:00:00Z", "2026-01-01T10:00:00Z", UserStatus.ACTIVE),
                row("2026, novije", "2026-11-20T18:00:00Z", "2026-03-01T10:00:00Z", UserStatus.ACTIVE)));

        List<Participation> result = new ArtistParticipationService(participations).getForArtist(ARTIST_ID);

        assertThat(result).extracting(Participation::opportunityTitle).containsExactly(
                "2027", "2026, novije", "2026, starije", "2025", "bez datuma, novije", "bez datuma, starije");
    }

    @Test
    void mapiraVrstuOrganizatoraIPlasmanTeSkrivaImeObrisanogOrganizatora() {
        when(participations.findVisibleByArtistId(ARTIST_ID)).thenReturn(List.of(
                row("Bijenale", "2026-11-20T18:00:00Z", "2026-01-01T10:00:00Z", UserStatus.DELETED)));

        Participation participation = new ArtistParticipationService(participations)
                .getForArtist(ARTIST_ID).getFirst();

        assertThat(participation.opportunityType().code()).isEqualTo("izlozba");
        assertThat(participation.opportunityType().name()).isEqualTo("Izložba");
        assertThat(participation.organizer().displayName()).isEqualTo("Obrisani korisnik");
        assertThat(participation.organizer().organizationName()).isEqualTo("Galerija Nova");
        assertThat(participation.eventStart()).isEqualTo(OffsetDateTime.parse("2026-11-20T18:00:00Z"));
        assertThat(participation.rank()).isEqualTo(2);
    }

    private static ArtistParticipationRow row(
            String title, String eventStart, String createdAt, UserStatus organizerStatus) {
        return new ArtistParticipationRow(
                UUID.randomUUID(), title,
                UUID.randomUUID(), "izlozba", "Izložba",
                UUID.randomUUID(), "Ivana Organizatorica", organizerStatus, "Galerija Nova",
                eventStart == null ? null : OffsetDateTime.parse(eventStart), (short) 2,
                OffsetDateTime.parse(createdAt));
    }
}
