package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.web.RequirementDto;
import hr.fer.artconnect.application.web.RequirementInput;
import hr.fer.artconnect.application.web.RequirementsResponse;
import hr.fer.artconnect.application.web.RequirementsUpdate;
import hr.fer.artconnect.application.web.RequirementsUpdateResult;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.service.OpportunityVisibilityPolicy;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequirementsService {
    private final OpportunityRepository opportunities;
    private final ApplicationRequirementRepository requirements;
    private final ApplicationRepository applications;
    private final ApplicationItemRepository applicationItems;
    private final ApplicationStatusService statusService;
    private final RequirementComplianceEvaluator complianceEvaluator;
    private final CurrentUserProvider currentUser;
    private final OpportunityVisibilityPolicy visibilityPolicy;
    private final SettingsService settings;
    private final Clock clock;

    public RequirementsService(OpportunityRepository opportunities,
            ApplicationRequirementRepository requirements, ApplicationRepository applications,
            ApplicationItemRepository applicationItems, ApplicationStatusService statusService,
            RequirementComplianceEvaluator complianceEvaluator, CurrentUserProvider currentUser,
            OpportunityVisibilityPolicy visibilityPolicy, SettingsService settings,
            @Qualifier("geocodingClock") Clock clock) {
        this.opportunities = opportunities;
        this.requirements = requirements;
        this.applications = applications;
        this.applicationItems = applicationItems;
        this.statusService = statusService;
        this.complianceEvaluator = complianceEvaluator;
        this.currentUser = currentUser;
        this.visibilityPolicy = visibilityPolicy;
        this.settings = settings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RequirementsResponse get(UUID opportunityId) {
        Opportunity opportunity = opportunities.findById(opportunityId)
                .orElseThrow(RequirementsService::notFound);
        User viewer = currentUser.getOptionalCurrentUser().orElse(null);
        if (!visibilityPolicy.canView(opportunity, viewer)) {
            throw notFound();
        }
        return new RequirementsResponse(requirements.findAllByOpportunity_IdOrderByPositionAsc(opportunityId)
                .stream().map(RequirementDto::from).toList());
    }

    @Transactional
    public RequirementsUpdateResult replace(UUID opportunityId, RequirementsUpdate input) {
        User organizer = requireOrganizer();
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(RequirementsService::notFound);
        if (!opportunity.getOrganizer().getId().equals(organizer.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Možete uređivati zahtjeve samo vlastite prilike.");
        }

        List<ApplicationRequirement> existing =
                requirements.findAllByOpportunity_IdOrderByPositionAsc(opportunityId);
        Map<UUID, ApplicationRequirement> existingById = new HashMap<>();
        existing.forEach(requirement -> existingById.put(requirement.getId(), requirement));
        validateItems(input.items(), existingById);

        Set<UUID> retainedIds = new HashSet<>();
        List<UUID> changedTypeIds = new ArrayList<>();
        List<ApplicationRequirement> replacements = new ArrayList<>(input.items().size());
        int position = 0;
        for (RequirementInput item : input.items()) {
            ApplicationRequirement requirement;
            if (item.id() == null) {
                requirement = ApplicationRequirement.create(opportunity, item.label(), item.type(),
                        item.maxCount().shortValue(), item.required(), (short) position);
            } else {
                requirement = existingById.get(item.id());
                retainedIds.add(item.id());
                if (requirement.getType() != item.type()) {
                    changedTypeIds.add(requirement.getId());
                }
                requirement.updateDetails(item.label(), item.type(), item.maxCount().shortValue(),
                        item.required(), (short) position);
            }
            replacements.add(requirement);
            position++;
        }

        if (!changedTypeIds.isEmpty()) {
            applicationItems.deleteAllByRequirementIdIn(changedTypeIds);
        }
        List<ApplicationRequirement> removed = existing.stream()
                .filter(requirement -> !retainedIds.contains(requirement.getId())).toList();
        requirements.deleteAll(removed);
        requirements.saveAll(replacements);
        // Brisanje mora stići u bazu prije čitanja stavki, inače učitane stavke pokazuju na obrisani zahtjev.
        requirements.flush();
        opportunity.markUpdated(OffsetDateTime.now(clock));

        int affectedApplications = markNonCompliantApplications(opportunityId, replacements);
        List<RequirementDto> data = requirements.findAllByOpportunity_IdOrderByPositionAsc(opportunityId)
                .stream().map(RequirementDto::from).toList();
        return new RequirementsUpdateResult(data, affectedApplications);
    }

    private int markNonCompliantApplications(UUID opportunityId, List<ApplicationRequirement> currentRequirements) {
        List<Application> candidates = applications.findAllByOpportunity_IdAndStatusInForUpdate(
                opportunityId, EnumSet.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW));
        if (candidates.isEmpty()) {
            return 0;
        }

        List<UUID> applicationIds = candidates.stream().map(Application::getId).toList();
        Map<UUID, List<ApplicationItem>> itemsByApplication = new HashMap<>();
        for (ApplicationItem item : applicationItems.findAllByApplication_IdIn(applicationIds)) {
            itemsByApplication.computeIfAbsent(item.getApplication().getId(), ignored -> new ArrayList<>()).add(item);
        }

        int affected = 0;
        for (Application application : candidates) {
            ApplicationStatus fromStatus = application.getStatus();
            List<RequirementComplianceEvaluator.UnsatisfiedRequirement> unsatisfied =
                    complianceEvaluator.evaluate(
                            itemsByApplication.getOrDefault(application.getId(), List.of()), currentRequirements);
            if (unsatisfied.isEmpty()) {
                continue;
            }
            String message = complianceEvaluator.generateMessage(unsatisfied);
            application.changeStatus(ApplicationStatus.NEEDS_INFO, message, OffsetDateTime.now(clock));
            statusService.recordTransition(application, fromStatus, message, null);
            affected++;
        }
        return affected;
    }

    private void validateItems(List<RequirementInput> items, Map<UUID, ApplicationRequirement> existingById) {
        List<FieldIssue> issues = new ArrayList<>();
        Set<UUID> seenIds = new HashSet<>();
        int fileCount = 0;
        for (int index = 0; index < items.size(); index++) {
            RequirementInput item = items.get(index);
            UUID id = item.id();
            if (id != null) {
                if (!seenIds.add(id)) {
                    issues.add(new FieldIssue("items[" + index + "].id",
                            "Isti zahtjev ne može biti naveden više puta."));
                } else if (!existingById.containsKey(id)) {
                    issues.add(new FieldIssue("items[" + index + "].id",
                            "Zahtjev ne pripada ovoj prilici."));
                }
            }
            if ((item.type() == RequirementType.IMAGES || item.type() == RequirementType.PDF)
                    && item.maxCount() != null) {
                fileCount += item.maxCount();
            }
        }

        int maxFiles = settings.getUploadLimits().applicationMaxFiles();
        if (fileCount > maxFiles) {
            issues.add(new FieldIssue("items",
                    "Zbroj datotečnih stavki (" + fileCount + ") prelazi najviše "
                            + maxFiles + " datoteka po prijavi."));
        }
        if (!issues.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Zahtjevi prijave nisu ispravni.", issues);
        }
    }

    private User requireOrganizer() {
        // Izmjena zahtjeva dira i priliku, pa prvo zaključavamo račun kao kod blokiranja organizatora.
        User organizer = currentUser.getCurrentUserForUpdate();
        if (organizer.getStatus() == UserStatus.ONBOARDING) {
            throw new ApiException(ErrorCode.ONBOARDING_REQUIRED, "Potrebno je odabrati ulogu.");
        }
        if (organizer.getRole() != UserRole.ORGANIZER) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Samo organizator može upravljati zahtjevima prijave.");
        }
        if (organizer.getStatus() == UserStatus.BLOCKED) {
            throw new ApiException(ErrorCode.USER_BLOCKED, "Korisnički račun je blokiran.");
        }
        if (organizer.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Korisnički račun nije aktivan.");
        }
        return organizer;
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, "Prilika nije pronađena.");
    }
}
