package hr.fer.artconnect.statistics.service;

import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.opportunity.web.CatalogRef;
import hr.fer.artconnect.statistics.domain.OrganizerStatisticsRepository;
import hr.fer.artconnect.statistics.web.ApplicationsByArtField;
import hr.fer.artconnect.statistics.web.ApplicationsByOpportunity;
import hr.fer.artconnect.statistics.web.OrganizerStatistics;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizerStatisticsService {
    private final OrganizerStatisticsRepository statistics;
    private final CurrentUserProvider currentUser;

    public OrganizerStatisticsService(OrganizerStatisticsRepository statistics, CurrentUserProvider currentUser) {
        this.statistics = statistics;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public OrganizerStatistics getMyStatistics() {
        var organizerId = currentUser.getCurrentUser().getId();
        List<ApplicationsByArtField> applicationsByArtField = statistics
                .countApplicationsByArtField(organizerId).stream()
                .map(row -> new ApplicationsByArtField(
                        new CatalogRef(row.getArtFieldId(), row.getCode(), row.getName()),
                        row.getApplicationCount()))
                .toList();
        long acceptedArtists = statistics.countAcceptedArtists(organizerId);
        List<ApplicationsByOpportunity> applicationsByOpportunity = statistics
                .countApplicationsByOpportunity(organizerId).stream()
                .map(row -> new ApplicationsByOpportunity(
                        row.getOpportunityId(), row.getTitle(), row.getApplicationCount()))
                .toList();
        return new OrganizerStatistics(applicationsByArtField, acceptedArtists, applicationsByOpportunity);
    }
}
