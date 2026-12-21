package hr.fer.artconnect.statistics.web;

import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.statistics.service.OrganizerStatisticsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.V1 + "/me/statistics")
public class OrganizerStatisticsController {
    private final OrganizerStatisticsService statistics;

    public OrganizerStatisticsController(OrganizerStatisticsService statistics) {
        this.statistics = statistics;
    }

    @GetMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public OrganizerStatistics getMyStatistics() {
        return statistics.getMyStatistics();
    }
}
