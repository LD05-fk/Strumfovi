package hr.fer.artconnect.opportunity.service;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.service.VisibilityPolicy;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class OpportunityVisibilityPolicy {
    private static final Set<OpportunityStatus> PUBLIC_STATUSES =
            Collections.unmodifiableSet(
                    EnumSet.of(OpportunityStatus.OPEN, OpportunityStatus.CLOSED,
                            OpportunityStatus.SELECTION, OpportunityStatus.FINISHED));

    private final OpportunityApplicantLookup applicants;

    public OpportunityVisibilityPolicy(OpportunityApplicantLookup applicants) {
        this.applicants = applicants;
    }

    public boolean canView(Opportunity opportunity, User viewer) {
        User organizer = opportunity.getOrganizer();
        // Skrivenu priliku vide vlasnik i administrator, a priliku blokiranog organizatora samo administrator.
        if (!VisibilityPolicy.canViewContent(organizer, opportunity.isHiddenByAdmin(), viewer)) {
            return false;
        }
        if (VisibilityPolicy.isOwnerOrAdministrator(organizer, viewer)) {
            return true;
        }
        if (!PUBLIC_STATUSES.contains(opportunity.getStatus())) {
            return false;
        }
        if (!opportunity.isArchived()) {
            return true;
        }
        // Arhiviranu priliku i dalje vidi umjetnik koji ima prijavu na nju, i povučenu.
        // Baza se pita samo u tom slučaju, pa ostali dohvati nemaju dodatni upit.
        return viewer != null && viewer.getRole() == UserRole.ARTIST
                && applicants.hasApplied(opportunity.getId(), viewer.getId());
    }

    public Set<OpportunityStatus> publicStatuses() {
        return PUBLIC_STATUSES;
    }
}
