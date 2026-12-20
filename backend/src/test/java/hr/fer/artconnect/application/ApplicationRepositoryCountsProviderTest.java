package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusCount;
import hr.fer.artconnect.application.service.ApplicationRepositoryCountsProvider;
import hr.fer.artconnect.opportunity.web.ApplicationCounts;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ApplicationRepositoryCountsProviderTest {
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ApplicationRepositoryCountsProvider provider = new ApplicationRepositoryCountsProvider(applications);

    @Test
    void brojiPoStatusuBezPovucenihITotalJeZbrojOstalih() {
        UUID first = UUID.randomUUID();
        UUID empty = UUID.randomUUID();
        List<UUID> ids = List.of(first, empty);
        when(applications.countByStatus(ids)).thenReturn(List.of(
                new ApplicationStatusCount(first, ApplicationStatus.SUBMITTED, 3L),
                new ApplicationStatusCount(first, ApplicationStatus.UNDER_REVIEW, 2L),
                new ApplicationStatusCount(first, ApplicationStatus.NEEDS_INFO, 1L),
                new ApplicationStatusCount(first, ApplicationStatus.ACCEPTED, 4L),
                new ApplicationStatusCount(first, ApplicationStatus.REJECTED, 5L),
                new ApplicationStatusCount(first, ApplicationStatus.WITHDRAWN, 7L)));

        var counts = provider.getCounts(ids);

        assertThat(counts.get(first)).isEqualTo(new ApplicationCounts(15, 3, 2, 1, 4, 5));
        assertThat(counts.get(empty)).isEqualTo(ApplicationCounts.ZERO);
    }

    @Test
    void praznaStranicaNePitaBazu() {
        assertThat(provider.getCounts(List.of())).isEmpty();
        verify(applications, never()).countByStatus(any());
    }
}
