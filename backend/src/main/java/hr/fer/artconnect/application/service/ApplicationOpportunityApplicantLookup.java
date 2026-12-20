package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.opportunity.service.OpportunityApplicantLookup;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ApplicationOpportunityApplicantLookup implements OpportunityApplicantLookup {
    private final ApplicationRepository applications;

    public ApplicationOpportunityApplicantLookup(ApplicationRepository applications) {
        this.applications = applications;
    }

    @Override
    public boolean hasApplied(UUID opportunityId, UUID artistId) {
        return applications.existsByOpportunity_IdAndArtist_Id(opportunityId, artistId);
    }

    @Override
    public Optional<UUID> findActiveApplicationId(UUID opportunityId, UUID artistId) {
        return applications.findActiveId(opportunityId, artistId);
    }
}
