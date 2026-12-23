package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.application.web.ApplicationDto;
import hr.fer.artconnect.application.web.ApplicationSummaryDto;
import hr.fer.artconnect.application.web.MyApplicationsQueryParams;
import hr.fer.artconnect.application.web.OpportunityApplicationsQueryParams;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.PageResponse;
import hr.fer.artconnect.common.SortParser;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Čitanje prijava: popis vlastitih prijava umjetnika i detalj prijave. */
@Service
public class ApplicationQueryService {
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final ApplicationRepository applications;
    private final ApplicationItemRepository items;
    private final ApplicationRequirementRepository requirements;
    private final ApplicationStatusHistoryRepository history;
    private final ApplicationArtworkImages artworkImages;
    private final ApplicationMapper mapper;
    private final CurrentUserProvider currentUser;
    private final OpportunityRepository opportunities;

    public ApplicationQueryService(ApplicationRepository applications, ApplicationItemRepository items,
            ApplicationRequirementRepository requirements, ApplicationStatusHistoryRepository history,
            ApplicationArtworkImages artworkImages, ApplicationMapper mapper, CurrentUserProvider currentUser,
            OpportunityRepository opportunities) {
        this.applications = applications;
        this.items = items;
        this.requirements = requirements;
        this.history = history;
        this.artworkImages = artworkImages;
        this.mapper = mapper;
        this.currentUser = currentUser;
        this.opportunities = opportunities;
    }

    /** Sve prijave umjetnika, i povučene te one na skrivene ili arhivirane prilike, najnovije prve. */
    @Transactional(readOnly = true)
    public PageResponse<ApplicationSummaryDto> listMine(MyApplicationsQueryParams params) {
        UUID artistId = currentUser.getCurrentUser().getId();
        Pageable pageable = params.toPageable(NEWEST_FIRST);
        Set<ApplicationStatus> statuses = params.getStatus();
        Page<Application> page = statuses == null || statuses.isEmpty()
                ? applications.findAllByArtist_Id(artistId, pageable)
                : applications.findAllByArtist_IdAndStatusIn(artistId, statuses, pageable);
        return PageResponse.from(page.map(mapper::toSummary));
    }

    /** Organizator vlasnik i administrator pregledavaju prijave, zadano bez povučenih. */
    @Transactional(readOnly = true)
    public PageResponse<ApplicationSummaryDto> listForOpportunity(
            UUID opportunityId, OpportunityApplicationsQueryParams params) {
        User viewer = currentUser.getCurrentUser();
        Opportunity opportunity = opportunities.findById(opportunityId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Prilika nije pronađena."));
        if (viewer.getRole() != UserRole.ADMIN
                && (viewer.getRole() != UserRole.ORGANIZER
                        || !opportunity.getOrganizer().getId().equals(viewer.getId()))) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Nemate pristup prijavama ove prilike.");
        }

        Sort sort = params.getSort() == null
                ? Sort.by(Sort.Order.desc("submittedAt"))
                : SortParser.parse(params.getSort(), Set.of("submittedAt"));
        Pageable pageable = params.toPageable(sort.and(Sort.by(Sort.Order.asc("id"))));
        Set<ApplicationStatus> statuses = params.getStatus();
        Page<Application> page = statuses == null || statuses.isEmpty()
                ? applications.findAllByOpportunity_IdAndStatusNot(
                        opportunityId, ApplicationStatus.WITHDRAWN, pageable)
                : applications.findAllByOpportunity_IdAndStatusIn(opportunityId, statuses, pageable);
        return PageResponse.from(page.map(mapper::toSummary));
    }

    /** Detalj vidi umjetnik vlasnik, organizator prilike i administrator; ostali dobivaju 403. */
    @Transactional(readOnly = true)
    public ApplicationDto get(UUID applicationId) {
        User viewer = currentUser.getCurrentUser();
        Application application = applications.findDetailById(applicationId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Prijava nije pronađena."));
        if (!canView(application, viewer)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Nemate pristup ovoj prijavi.");
        }
        return toDto(application);
    }

    /** Puna shema Application za prijavu koju je pozivatelj već smio vidjeti ili promijeniti. */
    public ApplicationDto toDto(Application application) {
        List<ApplicationItem> applicationItems = items.findAllForDetail(application.getId());
        return mapper.toDto(application, applicationItems,
                requirements.findAllByOpportunity_IdOrderByPositionAsc(application.getOpportunity().getId()),
                history.findAllByApplication_IdOrderByChangedAtAsc(application.getId()),
                artworkImages.of(applicationItems));
    }

    static boolean canView(Application application, User viewer) {
        if (viewer.getRole() == null) {
            return false;
        }
        return switch (viewer.getRole()) {
            case ADMIN -> true;
            case ARTIST -> application.getArtist().getId().equals(viewer.getId());
            case ORGANIZER -> application.getOpportunity().getOrganizer().getId().equals(viewer.getId());
        };
    }
}
