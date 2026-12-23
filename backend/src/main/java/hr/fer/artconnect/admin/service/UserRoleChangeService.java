package hr.fer.artconnect.admin.service;

import hr.fer.artconnect.admin.web.AdminUser;
import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.artist.domain.ArtistProfile;
import hr.fer.artconnect.artist.domain.ArtistProfileRepository;
import hr.fer.artconnect.auth.domain.OrganizerApproval;
import hr.fer.artconnect.auth.domain.OrganizerProfile;
import hr.fer.artconnect.auth.domain.OrganizerProfileRepository;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserRoleChangeService {
    private static final String SYSTEM_WITHDRAWAL_MESSAGE =
            "Prijava je povučena zbog promjene uloge korisnika.";
    private static final Set<ApplicationStatus> UNDECIDED_APPLICATION_STATUSES = Set.of(
            ApplicationStatus.SUBMITTED,
            ApplicationStatus.UNDER_REVIEW,
            ApplicationStatus.NEEDS_INFO);

    private final UserRepository users;
    private final OrganizerProfileRepository organizerProfiles;
    private final ArtistProfileRepository artistProfiles;
    private final OpportunityRepository opportunities;
    private final ApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final Clock clock;

    public UserRoleChangeService(UserRepository users, OrganizerProfileRepository organizerProfiles,
            ArtistProfileRepository artistProfiles, OpportunityRepository opportunities,
            ApplicationRepository applications, ApplicationStatusHistoryRepository history,
            @Qualifier("zagrebClock") Clock clock) {
        this.users = users;
        this.organizerProfiles = organizerProfiles;
        this.artistProfiles = artistProfiles;
        this.opportunities = opportunities;
        this.applications = applications;
        this.history = history;
        this.clock = clock;
    }

    @Transactional
    public AdminUser changeRole(UUID userId, UserRole newRole) {
        // Every role change takes these locks in the same order, serializing LAST_ADMIN checks.
        List<User> activeAdmins = users.findActiveAdministratorsForUpdate();
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Korisnik nije pronađen."));

        if (user.getStatus() != UserStatus.ACTIVE && user.getStatus() != UserStatus.BLOCKED) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Korisniku u ovom statusu nije moguće promijeniti ulogu.");
        }
        if (user.getRole() == newRole) {
            throw new ApiException(ErrorCode.SAME_ROLE, "Korisnik već ima odabranu ulogu.");
        }
        if (user.getStatus() == UserStatus.ACTIVE && user.getRole() == UserRole.ADMIN
                && newRole != UserRole.ADMIN && activeAdmins.size() == 1
                && activeAdmins.getFirst().getId().equals(userId)) {
            throw new ApiException(ErrorCode.LAST_ADMIN,
                    "Ulogu jedinog aktivnog administratora nije moguće promijeniti.");
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        if (user.getRole() == UserRole.ORGANIZER) {
            opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN)
                    .forEach(opportunity -> opportunity.changeStatus(OpportunityStatus.CLOSED, now));
        }
        if (user.getRole() == UserRole.ARTIST) {
            withdrawUndecidedApplications(user);
        }

        OrganizerApproval approval = newRole == UserRole.ORGANIZER ? OrganizerApproval.PENDING : null;
        user.changeRole(newRole, approval);
        if (newRole == UserRole.ORGANIZER && !organizerProfiles.existsById(userId)) {
            organizerProfiles.save(OrganizerProfile.createFor(user));
        } else if (newRole == UserRole.ARTIST && !artistProfiles.existsById(userId)) {
            artistProfiles.save(ArtistProfile.forUser(user));
        }

        String organizationName = organizerProfiles.findById(userId)
                .map(OrganizerProfile::getOrganizationName)
                .orElse(null);
        return AdminUserMapper.toAdminUser(user, organizationName);
    }

    private void withdrawUndecidedApplications(User artist) {
        List<Application> undecided = applications.findByArtistIdAndStatusInForUpdate(
                artist.getId(), UNDECIDED_APPLICATION_STATUSES);
        for (Application application : undecided) {
            ApplicationStatus fromStatus = application.getStatus();
            application.changeStatus(ApplicationStatus.WITHDRAWN, SYSTEM_WITHDRAWAL_MESSAGE);
            history.save(ApplicationStatusHistory.record(application, fromStatus,
                    ApplicationStatus.WITHDRAWN, SYSTEM_WITHDRAWAL_MESSAGE, null));
        }
    }
}
