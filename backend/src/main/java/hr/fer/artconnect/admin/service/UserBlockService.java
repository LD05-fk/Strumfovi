package hr.fer.artconnect.admin.service;

import hr.fer.artconnect.admin.web.AdminUser;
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
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserBlockService {
    private final UserRepository users;
    private final OrganizerProfileRepository profiles;
    private final OpportunityRepository opportunities;
    private final Clock clock;

    public UserBlockService(UserRepository users, OrganizerProfileRepository profiles,
            OpportunityRepository opportunities, @Qualifier("zagrebClock") Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.opportunities = opportunities;
        this.clock = clock;
    }

    @Transactional
    public AdminUser block(UUID userId, UUID adminId) {
        if (userId.equals(adminId)) {
            throw new ApiException(ErrorCode.CANNOT_BLOCK_SELF, "Ne možete blokirati vlastiti račun.");
        }

        User user = findUserForUpdate(userId);
        if (user.getStatus() != UserStatus.ACTIVE && user.getStatus() != UserStatus.ONBOARDING) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION, "Korisnika u ovom statusu nije moguće blokirati.");
        }

        // Račun i njegove otvorene prilike spremaju se zajedno na kraju transakcije.
        OffsetDateTime now = OffsetDateTime.now(clock);
        user.block(now);
        if (user.getRole() == UserRole.ORGANIZER) {
            var openOpportunities = opportunities.findByOrganizerIdAndStatus(userId, OpportunityStatus.OPEN);
            for (var opportunity : openOpportunities) {
                opportunity.changeStatus(OpportunityStatus.CLOSED, now);
            }
        }

        // Postojeći filter će pri sljedećem zahtjevu pročitati status i poništiti sesiju.
        return toAdminUser(user);
    }

    @Transactional
    public AdminUser unblock(UUID userId) {
        User user = findUserForUpdate(userId);
        if (user.getStatus() != UserStatus.BLOCKED) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION, "Odblokirati možete samo blokirani račun.");
        }

        // Vraćamo pristup računu. Zatvorene prilike otvara organizator kad za to postoje uvjeti.
        user.unblock();
        return toAdminUser(user);
    }

    private User findUserForUpdate(UUID userId) {
        return users.findByIdForUpdate(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Korisnik nije pronađen."));
    }

    private AdminUser toAdminUser(User user) {
        // Popis korisnika i ove akcije vraćaju isti prikaz, uključujući naziv organizacije.
        String organizationName = profiles.findById(user.getId())
                .map(OrganizerProfile::getOrganizationName)
                .orElse(null);
        return AdminUserMapper.toAdminUser(user, organizationName);
    }
}
