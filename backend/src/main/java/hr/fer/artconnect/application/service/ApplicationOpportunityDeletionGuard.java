package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.service.OpportunityDeletionGuard;
import org.springframework.stereotype.Component;

/**
 * Prilika s ijednom prijavom, i povučenom, ne smije se obrisati jer bi brisanje kaskadno uklonilo
 * prijave umjetnika. Organizator je umjesto toga arhivira.
 */
@Component
public class ApplicationOpportunityDeletionGuard implements OpportunityDeletionGuard {
    private final ApplicationRepository applications;

    public ApplicationOpportunityDeletionGuard(ApplicationRepository applications) {
        this.applications = applications;
    }

    @Override
    public void ensureDeletable(Opportunity opportunity) {
        if (applications.existsByOpportunity_Id(opportunity.getId())) {
            throw new ApiException(ErrorCode.HAS_APPLICATIONS,
                    "Prilika ima prijave pa se ne može obrisati. Možete je arhivirati.");
        }
    }
}
