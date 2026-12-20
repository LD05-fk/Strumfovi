package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.web.ApplicationDto;
import hr.fer.artconnect.application.web.ApplicationItemDto;
import hr.fer.artconnect.application.web.ApplicationSummaryDto;
import hr.fer.artconnect.application.web.RequirementDto;
import hr.fer.artconnect.artwork.domain.ArtworkImage;
import hr.fer.artconnect.artwork.service.ArtworkMapper;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.file.service.StoredFileDto;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Servis dohvaća podatke; mapper samo oblikuje shemu Application, bez poziva baze. */
@Component
public class ApplicationMapper {
    /** Nezadovoljene zahtjeve javljamo samo dok se prijava još obrađuje i može dopuniti. */
    private static final Set<ApplicationStatus> EVALUATED_STATUSES = EnumSet.of(
            ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.NEEDS_INFO);

    private final ArtworkMapper artworkMapper;
    private final RequirementComplianceEvaluator compliance;

    public ApplicationMapper(ArtworkMapper artworkMapper, RequirementComplianceEvaluator compliance) {
        this.artworkMapper = artworkMapper;
        this.compliance = compliance;
    }

    public ApplicationDto toDto(Application application, List<ApplicationItem> items,
            List<ApplicationRequirement> requirements, List<ApplicationStatusHistory> history,
            Map<UUID, List<ArtworkImage>> imagesByArtwork) {
        return new ApplicationDto(
                application.getId(), application.getStatus(), application.getStatusMessage(),
                application.getSubmittedAt(), application.getDecidedAt(),
                opportunityRef(application.getOpportunity()),
                userSummary(application.getArtist()),
                items.stream().map(item -> item(item, imagesByArtwork)).toList(),
                requirements.stream().map(RequirementDto::from).toList(),
                missingRequirementIds(application.getStatus(), items, requirements),
                history.stream().map(ApplicationMapper::historyEntry).toList());
    }

    public ApplicationSummaryDto toSummary(Application application) {
        return new ApplicationSummaryDto(
                application.getId(), application.getStatus(), application.getStatusMessage(),
                application.getSubmittedAt(), application.getDecidedAt(),
                opportunityRef(application.getOpportunity()),
                userSummary(application.getArtist()));
    }

    private List<UUID> missingRequirementIds(ApplicationStatus status, List<ApplicationItem> items,
            List<ApplicationRequirement> requirements) {
        if (!EVALUATED_STATUSES.contains(status)) {
            return List.of();
        }
        return compliance.evaluate(items, requirements).stream()
                .map(unsatisfied -> unsatisfied.requirement().getId()).toList();
    }

    private ApplicationItemDto item(ApplicationItem item, Map<UUID, List<ArtworkImage>> imagesByArtwork) {
        return new ApplicationItemDto(item.getId(), item.getRequirement().getId(), item.getTextValue(),
                item.getUrlValue(),
                item.getFile() == null ? null : StoredFileDto.from(item.getFile()),
                item.getArtwork() == null ? null : artworkMapper.toDto(item.getArtwork(),
                        imagesByArtwork.getOrDefault(item.getArtwork().getId(), List.of())));
    }

    private static ApplicationDto.OpportunityRef opportunityRef(Opportunity opportunity) {
        return new ApplicationDto.OpportunityRef(opportunity.getId(), opportunity.getTitle(),
                opportunity.getStatus(), opportunity.getEventStart());
    }

    private static ApplicationDto.UserSummary userSummary(User user) {
        boolean deleted = user.getStatus() == UserStatus.DELETED;
        return new ApplicationDto.UserSummary(user.getId(),
                deleted ? "Obrisani korisnik" : user.getDisplayName(),
                deleted ? null : user.getAvatarUrl(), deleted);
    }

    private static ApplicationDto.StatusHistoryEntry historyEntry(ApplicationStatusHistory entry) {
        return new ApplicationDto.StatusHistoryEntry(entry.getFromStatus(), entry.getToStatus(),
                entry.getMessage(), entry.getChangedAt(), entry.getChangedBy() == null);
    }
}
