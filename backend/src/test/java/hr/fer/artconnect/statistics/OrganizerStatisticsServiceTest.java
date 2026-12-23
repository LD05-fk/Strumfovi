package hr.fer.artconnect.statistics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.opportunity.web.CatalogRef;
import hr.fer.artconnect.statistics.domain.ArtFieldApplicationCount;
import hr.fer.artconnect.statistics.domain.OpportunityApplicationCount;
import hr.fer.artconnect.statistics.domain.OrganizerStatisticsRepository;
import hr.fer.artconnect.statistics.service.OrganizerStatisticsService;
import hr.fer.artconnect.support.TestUsers;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrganizerStatisticsServiceTest {
    private final OrganizerStatisticsRepository statistics = mock(OrganizerStatisticsRepository.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final OrganizerStatisticsService service = new OrganizerStatisticsService(statistics, currentUser);
    private final UUID organizerId = UUID.randomUUID();
    private final User organizer = TestUsers.user(
            organizerId, "google", "organizer@example.test", UserRole.ORGANIZER, UserStatus.ACTIVE);

    @Test
    void mapiraProjekcijeUStatistikeDto() {
        UUID fieldId = UUID.randomUUID();
        UUID opportunityId = UUID.randomUUID();
        ArtFieldApplicationCount fieldRow = mock(ArtFieldApplicationCount.class);
        when(fieldRow.getArtFieldId()).thenReturn(fieldId);
        when(fieldRow.getCode()).thenReturn("slikarstvo");
        when(fieldRow.getName()).thenReturn("Slikarstvo");
        when(fieldRow.getApplicationCount()).thenReturn(3L);
        OpportunityApplicationCount opportunityRow = mock(OpportunityApplicationCount.class);
        when(opportunityRow.getOpportunityId()).thenReturn(opportunityId);
        when(opportunityRow.getTitle()).thenReturn("Ljetni salon");
        when(opportunityRow.getApplicationCount()).thenReturn(2L);
        when(currentUser.getCurrentUser()).thenReturn(organizer);
        when(statistics.countApplicationsByArtField(organizerId)).thenReturn(List.of(fieldRow));
        when(statistics.countAcceptedArtists(organizerId)).thenReturn(1L);
        when(statistics.countApplicationsByOpportunity(organizerId)).thenReturn(List.of(opportunityRow));

        var result = service.getMyStatistics();

        assertThat(result.applicationsByArtField())
                .containsExactly(new hr.fer.artconnect.statistics.web.ApplicationsByArtField(
                        new CatalogRef(fieldId, "slikarstvo", "Slikarstvo"), 3L));
        assertThat(result.acceptedArtists()).isEqualTo(1L);
        assertThat(result.applicationsByOpportunity())
                .containsExactly(new hr.fer.artconnect.statistics.web.ApplicationsByOpportunity(
                        opportunityId, "Ljetni salon", 2L));
        verify(statistics).countApplicationsByArtField(organizerId);
        verify(statistics).countAcceptedArtists(organizerId);
        verify(statistics).countApplicationsByOpportunity(organizerId);
    }

    @Test
    void prazanRezultatDajePraznePopiseIBrojNula() {
        when(currentUser.getCurrentUser()).thenReturn(organizer);
        when(statistics.countApplicationsByArtField(organizerId)).thenReturn(List.of());
        when(statistics.countAcceptedArtists(organizerId)).thenReturn(0L);
        when(statistics.countApplicationsByOpportunity(organizerId)).thenReturn(List.of());

        var result = service.getMyStatistics();

        assertThat(result.applicationsByArtField()).isEmpty();
        assertThat(result.acceptedArtists()).isZero();
        assertThat(result.applicationsByOpportunity()).isEmpty();
        verify(statistics).countApplicationsByArtField(organizerId);
        verify(statistics).countAcceptedArtists(organizerId);
        verify(statistics).countApplicationsByOpportunity(organizerId);
    }
}
