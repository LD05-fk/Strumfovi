package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusCount;
import hr.fer.artconnect.opportunity.service.ApplicationCountsProvider;
import hr.fer.artconnect.opportunity.web.ApplicationCounts;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ApplicationRepositoryCountsProvider implements ApplicationCountsProvider {
    private final ApplicationRepository applications;

    public ApplicationRepositoryCountsProvider(ApplicationRepository applications) {
        this.applications = applications;
    }

    @Override
    public Map<UUID, ApplicationCounts> getCounts(Collection<UUID> opportunityIds) {
        Map<UUID, Map<ApplicationStatus, Long>> byOpportunity = new HashMap<>();
        if (!opportunityIds.isEmpty()) {
            for (ApplicationStatusCount row : applications.countByStatus(opportunityIds)) {
                byOpportunity.computeIfAbsent(row.opportunityId(), id -> new EnumMap<>(ApplicationStatus.class))
                        .put(row.status(), row.count());
            }
        }
        Map<UUID, ApplicationCounts> counts = new HashMap<>();
        for (UUID opportunityId : opportunityIds) {
            Map<ApplicationStatus, Long> byStatus = byOpportunity.getOrDefault(opportunityId, Map.of());
            counts.put(opportunityId, ApplicationCounts.of(
                    byStatus.getOrDefault(ApplicationStatus.SUBMITTED, 0L),
                    byStatus.getOrDefault(ApplicationStatus.UNDER_REVIEW, 0L),
                    byStatus.getOrDefault(ApplicationStatus.NEEDS_INFO, 0L),
                    byStatus.getOrDefault(ApplicationStatus.ACCEPTED, 0L),
                    byStatus.getOrDefault(ApplicationStatus.REJECTED, 0L)));
        }
        return counts;
    }
}
