package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.application.web.ApplicationDto;
import hr.fer.artconnect.application.web.ApplicationInput;
import hr.fer.artconnect.application.web.ApplicationItemInput;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkImage;
import hr.fer.artconnect.artwork.domain.ArtworkImageRepository;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.opportunity.service.OpportunityVisibilityPolicy;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationSubmissionService {
    private final OpportunityRepository opportunities;
    private final ApplicationRepository applications;
    private final ApplicationItemRepository applicationItems;
    private final ApplicationStatusHistoryRepository history;
    private final ApplicationRequirementRepository requirements;
    private final StoredFileRepository files;
    private final ArtworkRepository artworks;
    private final ArtworkImageRepository artworkImages;
    private final ApplicationItemsValidator validator;
    private final ApplicationMapper mapper;
    private final CurrentUserProvider currentUser;
    private final OpportunityVisibilityPolicy visibilityPolicy;
    private final Clock clock;

    public ApplicationSubmissionService(OpportunityRepository opportunities, ApplicationRepository applications,
            ApplicationItemRepository applicationItems, ApplicationStatusHistoryRepository history,
            ApplicationRequirementRepository requirements, StoredFileRepository files, ArtworkRepository artworks,
            ArtworkImageRepository artworkImages, ApplicationItemsValidator validator, ApplicationMapper mapper,
            CurrentUserProvider currentUser, OpportunityVisibilityPolicy visibilityPolicy,
            @Qualifier("geocodingClock") Clock clock) {
        this.opportunities = opportunities;
        this.applications = applications;
        this.applicationItems = applicationItems;
        this.history = history;
        this.requirements = requirements;
        this.files = files;
        this.artworks = artworks;
        this.artworkImages = artworkImages;
        this.validator = validator;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.visibilityPolicy = visibilityPolicy;
        this.clock = clock;
    }

    @Transactional
    public ApplicationDto submit(UUID opportunityId, ApplicationInput input) {
        User artist = currentUser.getCurrentUser();
        if (artist.getStatus() == UserStatus.BLOCKED) {
            throw new ApiException(ErrorCode.USER_BLOCKED, "Korisnički račun je blokiran.");
        }
        // Zaključana prilika serijalizira istovremene predaje (ALREADY_APPLIED umjesto greške indeksa
        // ux_app_active), a zatvaranje po roku i izmjena zahtjeva čekaju kraj predaje.
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .filter(found -> !found.isArchived() && visibilityPolicy.canView(found, artist))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Prilika nije pronađena."));
        ensureCanApply(opportunity, OffsetDateTime.now(clock),
                applications.findActiveId(opportunityId, artist.getId()).isPresent());

        List<ApplicationRequirement> opportunityRequirements =
                requirements.findAllByOpportunity_IdOrderByPositionAsc(opportunityId);
        validator.validate(opportunityRequirements, input.items(), artist.getId(), null);

        Application application = applications.save(Application.create(opportunity, artist));
        List<ApplicationItem> items = applicationItems.saveAll(
                items(application, opportunityRequirements, input.items()));
        ApplicationStatusHistory first = history.save(ApplicationStatusHistory.record(
                application, null, ApplicationStatus.SUBMITTED, null, artist));

        return mapper.toDto(application, items, opportunityRequirements, List.of(first), imagesOf(items));
    }

    /** Redoslijed provjera: OPPORTUNITY_NOT_OPEN, zatim DEADLINE_PASSED, zatim ALREADY_APPLIED. */
    public static void ensureCanApply(Opportunity opportunity, OffsetDateTime now, boolean hasActiveApplication) {
        if (opportunity.getStatus() != OpportunityStatus.OPEN) {
            throw new ApiException(ErrorCode.OPPORTUNITY_NOT_OPEN, "Prijave na ovu priliku nisu otvorene.");
        }
        // Posao zatvaranja izvodi se svake minute, pa rok provjeravamo i ovdje.
        if (!opportunity.getDeadline().isAfter(now)) {
            throw new ApiException(ErrorCode.DEADLINE_PASSED, "Rok za prijavu je prošao.");
        }
        if (hasActiveApplication) {
            throw new ApiException(ErrorCode.ALREADY_APPLIED, "Već imate prijavu na ovu priliku.");
        }
    }

    private List<ApplicationItem> items(Application application, List<ApplicationRequirement> opportunityRequirements,
            List<ApplicationItemInput> inputs) {
        Map<UUID, ApplicationRequirement> requirementsById = opportunityRequirements.stream()
                .collect(Collectors.toMap(ApplicationRequirement::getId, Function.identity()));
        Map<UUID, StoredFile> filesById = files.findAllById(ids(inputs, ApplicationItemInput::fileId)).stream()
                .collect(Collectors.toMap(StoredFile::getId, Function.identity()));
        Map<UUID, Artwork> artworksById = artworks.findAllById(ids(inputs, ApplicationItemInput::artworkId))
                .stream().collect(Collectors.toMap(Artwork::getId, Function.identity()));

        // position je redni broj stavke unutar njezina zahtjeva, redoslijedom slanja.
        Map<UUID, Integer> nextPosition = new HashMap<>();
        List<ApplicationItem> items = new ArrayList<>(inputs.size());
        for (ApplicationItemInput input : inputs) {
            ApplicationRequirement requirement = requirementsById.get(input.requirementId());
            short position = (short) (nextPosition.merge(requirement.getId(), 1, Integer::sum) - 1);
            items.add(switch (requirement.getType()) {
                case TEXT -> ApplicationItem.ofText(application, requirement, input.textValue(), position);
                case LINK -> ApplicationItem.ofUrl(application, requirement, input.urlValue(), position);
                case IMAGES, PDF -> ApplicationItem.ofFile(application, requirement,
                        filesById.get(input.fileId()), position);
                case PORTFOLIO_WORKS -> ApplicationItem.ofArtwork(application, requirement,
                        artworksById.get(input.artworkId()), position);
            });
        }
        return items;
    }

    private Map<UUID, List<ArtworkImage>> imagesOf(List<ApplicationItem> items) {
        List<UUID> artworkIds = items.stream().map(ApplicationItem::getArtwork).filter(Objects::nonNull)
                .map(Artwork::getId).distinct().toList();
        if (artworkIds.isEmpty()) {
            return Map.of();
        }
        return artworkImages.findAllWithFileByArtworkIds(artworkIds).stream()
                .collect(Collectors.groupingBy(image -> image.getArtwork().getId()));
    }

    private static List<UUID> ids(List<ApplicationItemInput> inputs, Function<ApplicationItemInput, UUID> id) {
        return inputs.stream().map(id).filter(Objects::nonNull).distinct().toList();
    }
}
