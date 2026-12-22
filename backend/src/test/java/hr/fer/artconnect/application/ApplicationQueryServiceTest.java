package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistoryRepository;
import hr.fer.artconnect.application.service.ApplicationArtworkImages;
import hr.fer.artconnect.application.service.ApplicationMapper;
import hr.fer.artconnect.application.service.ApplicationQueryService;
import hr.fer.artconnect.application.service.RequirementComplianceEvaluator;
import hr.fer.artconnect.application.web.MyApplicationsQueryParams;
import hr.fer.artconnect.application.web.OpportunityApplicationsQueryParams;
import hr.fer.artconnect.artwork.service.ArtworkMapper;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.support.TestUsers;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

class ApplicationQueryServiceTest {
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ApplicationItemRepository items = mock(ApplicationItemRepository.class);
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final ApplicationQueryService service = new ApplicationQueryService(applications, items,
            mock(ApplicationRequirementRepository.class), mock(ApplicationStatusHistoryRepository.class),
            mock(ApplicationArtworkImages.class),
            new ApplicationMapper(new ArtworkMapper(), new RequirementComplianceEvaluator()), currentUser, opportunities);

    private final User artist = user(UserRole.ARTIST);
    private final User organizer = user(UserRole.ORGANIZER);
    private final Application application = application(organizer, artist);

    @Test
    void popisBezFiltraVracaSvePrijaveNajnovijePrve() {
        when(currentUser.getCurrentUser()).thenReturn(artist);
        when(applications.findAllByArtist_Id(eq(artist.getId()), any())).thenReturn(page(application));

        var result = service.listMine(new MyApplicationsQueryParams());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(applications).findAllByArtist_Id(eq(artist.getId()), pageable.capture());
        verify(applications, never()).findAllByArtist_IdAndStatusIn(any(), any(), any());
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(result.data()).singleElement()
                .satisfies(summary -> assertThat(summary.id()).isEqualTo(application.getId()));
        assertThat(result.meta().total()).isEqualTo(1);
    }

    @Test
    void popisSFiltromTraziSamoZadaneStatuse() {
        when(currentUser.getCurrentUser()).thenReturn(artist);
        when(applications.findAllByArtist_IdAndStatusIn(any(), any(), any())).thenReturn(page());
        MyApplicationsQueryParams params = new MyApplicationsQueryParams();
        params.setStatus(Set.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.NEEDS_INFO));
        params.setPage(3);
        params.setPageSize(5);

        service.listMine(params);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(applications).findAllByArtist_IdAndStatusIn(eq(artist.getId()),
                eq(Set.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.NEEDS_INFO)), pageable.capture());
        verify(applications, never()).findAllByArtist_Id(any(), any());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    void popisPrilikeBezFiltraIskljucujePovuceneISortiraPoPredaji() {
        when(currentUser.getCurrentUser()).thenReturn(organizer);
        when(opportunities.findById(application.getOpportunity().getId()))
                .thenReturn(Optional.of(application.getOpportunity()));
        when(applications.findAllByOpportunity_IdAndStatusNot(any(), any(), any())).thenReturn(page(application));

        service.listForOpportunity(application.getOpportunity().getId(), new OpportunityApplicationsQueryParams());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(applications).findAllByOpportunity_IdAndStatusNot(
                eq(application.getOpportunity().getId()), eq(ApplicationStatus.WITHDRAWN), pageable.capture());
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.asc("id")));
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    void popisPrilikePodrzavaViseStatusaIRastuciSort() {
        when(currentUser.getCurrentUser()).thenReturn(organizer);
        when(opportunities.findById(application.getOpportunity().getId()))
                .thenReturn(Optional.of(application.getOpportunity()));
        when(applications.findAllByOpportunity_IdAndStatusIn(any(), any(), any())).thenReturn(page(application));
        OpportunityApplicationsQueryParams params = new OpportunityApplicationsQueryParams();
        params.setStatus(Set.of(ApplicationStatus.SUBMITTED, ApplicationStatus.NEEDS_INFO));
        params.setSort("submittedAt");

        service.listForOpportunity(application.getOpportunity().getId(), params);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(applications).findAllByOpportunity_IdAndStatusIn(
                eq(application.getOpportunity().getId()),
                eq(Set.of(ApplicationStatus.SUBMITTED, ApplicationStatus.NEEDS_INFO)), pageable.capture());
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.asc("submittedAt"), Sort.Order.asc("id")));
    }

    @Test
    void popisPrilikeVlasnistvoProvjeravaPrijeDohvataPrijava() {
        User otherOrganizer = user(UserRole.ORGANIZER);
        when(currentUser.getCurrentUser()).thenReturn(otherOrganizer);
        when(opportunities.findById(application.getOpportunity().getId()))
                .thenReturn(Optional.of(application.getOpportunity()));

        assertThatThrownBy(() -> service.listForOpportunity(
                application.getOpportunity().getId(), new OpportunityApplicationsQueryParams()))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.FORBIDDEN));
        verify(applications, never()).findAllByOpportunity_IdAndStatusNot(any(), any(), any());
    }

    @Test
    void detaljVideVlasnikOrganizatorPrilikeIAdministrator() {
        when(applications.findDetailById(application.getId())).thenReturn(Optional.of(application));

        for (User viewer : List.of(artist, organizer, user(UserRole.ADMIN))) {
            when(currentUser.getCurrentUser()).thenReturn(viewer);
            assertThat(service.get(application.getId()).id()).isEqualTo(application.getId());
        }
    }

    @Test
    void drugiUmjetnikIDrugiOrganizatorDobivaju403() {
        when(applications.findDetailById(application.getId())).thenReturn(Optional.of(application));

        for (User viewer : List.of(user(UserRole.ARTIST), user(UserRole.ORGANIZER))) {
            when(currentUser.getCurrentUser()).thenReturn(viewer);
            assertThatThrownBy(() -> service.get(application.getId()))
                    .isInstanceOfSatisfying(ApiException.class,
                            error -> assertThat(error.getCode()).isEqualTo(ErrorCode.FORBIDDEN));
        }
        verify(items, never()).findAllForDetail(any());
    }

    @Test
    void nepostojecaPrijavaVraca404() {
        when(currentUser.getCurrentUser()).thenReturn(artist);
        UUID missing = UUID.randomUUID();
        when(applications.findDetailById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(missing))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    private static Page<Application> page(Application... content) {
        return new PageImpl<>(List.of(content));
    }

    private static User user(UserRole role) {
        UUID id = UUID.randomUUID();
        return TestUsers.user(id, id.toString(), id + "@test.hr", role, UserStatus.ACTIVE);
    }

    static Application application(User organizer, User artist) {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-13T10:00:00Z");
        Opportunity opportunity = Opportunity.create(organizer, null, Set.of(), "Prilika", "Opis",
                now.plusDays(1), null, null, Location.online("https://example.org"), null, null, now);
        ReflectionTestUtils.setField(opportunity, "id", UUID.randomUUID());
        Application application = Application.create(opportunity, artist);
        ReflectionTestUtils.setField(application, "id", UUID.randomUUID());
        return application;
    }
}
