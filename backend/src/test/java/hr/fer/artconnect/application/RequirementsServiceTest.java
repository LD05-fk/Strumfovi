package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationRequirementRepository;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.service.ApplicationStatusService;
import hr.fer.artconnect.application.service.RequirementComplianceEvaluator;
import hr.fer.artconnect.application.service.RequirementsService;
import hr.fer.artconnect.application.web.RequirementInput;
import hr.fer.artconnect.application.web.RequirementsUpdate;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.catalog.web.UploadLimits;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.opportunity.service.OpportunityApplicantLookup;
import hr.fer.artconnect.opportunity.service.OpportunityVisibilityPolicy;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class RequirementsServiceTest {
    private static final UUID OPPORTUNITY_ID = UUID.randomUUID();
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-13T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final ApplicationRequirementRepository requirements = mock(ApplicationRequirementRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ApplicationItemRepository applicationItems = mock(ApplicationItemRepository.class);
    private final ApplicationStatusService statusService = mock(ApplicationStatusService.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final SettingsService settings = mock(SettingsService.class);
    private final User owner = TestUsers.user(UUID.randomUUID(), "owner", "owner@test.hr",
            UserRole.ORGANIZER, UserStatus.ACTIVE);
    private final Opportunity opportunity = Opportunity.create(owner, null, Set.of(), "Prilika", "Opis",
            NOW.plusDays(1), null, null, Location.online("https://example.org"), null, null, NOW);
    private final RequirementsService service = new RequirementsService(opportunities, requirements,
            applications, applicationItems, statusService, new RequirementComplianceEvaluator(), currentUser,
            new OpportunityVisibilityPolicy(mock(OpportunityApplicantLookup.class)), settings, CLOCK);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(opportunity, "id", OPPORTUNITY_ID);
        when(currentUser.getCurrentUserForUpdate()).thenReturn(owner);
        when(opportunities.findByIdForUpdate(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(settings.getUploadLimits()).thenReturn(new UploadLimits(1, 1, 1, 1, 10));
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of());
    }

    @Test
    void getVraćaPrazanPopisAkoPrilikaNemaZahtjeva() {
        ReflectionTestUtils.setField(opportunity, "status", OpportunityStatus.OPEN);
        when(opportunities.findById(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(currentUser.getOptionalCurrentUser()).thenReturn(Optional.empty());
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID)).thenReturn(List.of());

        assertThat(service.get(OPPORTUNITY_ID).data()).isEmpty();
    }

    @Test
    void getVraćaZahtjeveSortiranePoPosition() {
        ReflectionTestUtils.setField(opportunity, "status", OpportunityStatus.OPEN);
        when(opportunities.findById(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(currentUser.getOptionalCurrentUser()).thenReturn(Optional.of(owner));
        var first = requirement("Prvi", RequirementType.TEXT, 0);
        var second = requirement("Drugi", RequirementType.PDF, 1);
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(first, second));

        assertThat(service.get(OPPORTUNITY_ID).data())
                .extracting(item -> item.label())
                .containsExactly("Prvi", "Drugi");
    }

    @Test
    void replaceAžuriraBrišeUmećeIOdređujePositionPremaUlaznomNizu() {
        var retained = requirement("Staro", RequirementType.TEXT, 0);
        var removed = requirement("Izbrisati", RequirementType.PDF, 1);
        List<ApplicationRequirement> saved = new ArrayList<>();
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(retained, removed), List.of());
        when(requirements.saveAll(any())).thenAnswer(invocation -> {
            invocation.<Iterable<ApplicationRequirement>>getArgument(0).forEach(saved::add);
            return saved;
        });
        var update = new RequirementsUpdate(List.of(
                new RequirementInput(retained.getId(), "  Novo ime  ", RequirementType.TEXT, 2, false),
                new RequirementInput(null, "Umetnuti", RequirementType.LINK, 1, true)));

        service.replace(OPPORTUNITY_ID, update);

        assertThat(retained.getLabel()).isEqualTo("Novo ime");
        assertThat(retained.getMaxCount()).isEqualTo((short) 2);
        assertThat(retained.isRequired()).isFalse();
        assertThat(retained.getPosition()).isZero();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(1).getLabel()).isEqualTo("Umetnuti");
        assertThat(saved.get(1).getPosition()).isEqualTo((short) 1);
        verify(requirements).deleteAll(List.of(removed));
    }

    @Test
    void promjenaVrsteZadržavaPostojećiZahtjev() {
        var existing = requirement("Slike", RequirementType.IMAGES, 0);
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(existing), List.of(existing));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                new RequirementInput(existing.getId(), "Tekst", RequirementType.TEXT, 1, true))));

        assertThat(result.data()).singleElement()
                .satisfies(item -> {
                    assertThat(item.label()).isEqualTo("Tekst");
                    assertThat(item.type()).isEqualTo(RequirementType.TEXT);
                });
    }

    @Test
    void datotečniZahtjeviNaGraniciPostavkeProlaze() {
        when(settings.getUploadLimits()).thenReturn(new UploadLimits(1, 1, 1, 1, 10));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(), List.of(
                        requirement("Slike", RequirementType.IMAGES, 0),
                        requirement("PDF", RequirementType.PDF, 1)));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                input("Slike", RequirementType.IMAGES, 6),
                input("PDF", RequirementType.PDF, 4))));

        assertThat(result.affectedApplications()).isZero();
        assertThat(result.data()).hasSize(2);
    }

    @Test
    void datotečniZahtjeviIznadGraniceVraćaju400BezPromjene() {
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                input("Slike", RequirementType.IMAGES, 6),
                input("PDF", RequirementType.PDF, 5)))))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
                    assertThat(error.getDetails()).extracting(issue -> issue.field()).containsExactly("items");
                    assertThat(error.getDetails().getFirst().issue()).contains("(11)", "10");
                });
        verify(requirements, never()).saveAll(any());
        verify(requirements, never()).deleteAll(any());
    }

    @Test
    void novaObaveznaStavkaPrebacujePredanuPrijavuUNeedsInfo() {
        Application application = application(ApplicationStatus.SUBMITTED);
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of(application));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(), List.of(requirement("Motivacijsko pismo", RequirementType.TEXT, 0)));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(applicationItems.findAllByApplication_IdIn(anyCollection())).thenReturn(List.of());

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                input("Motivacijsko pismo", RequirementType.TEXT, 1))));

        assertThat(result.affectedApplications()).isEqualTo(1);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.NEEDS_INFO);
        assertThat(application.getStatusMessage()).contains("Motivacijsko pismo");
        verify(statusService).recordTransition(eq(application), eq(ApplicationStatus.SUBMITTED),
                eq(application.getStatusMessage()), isNull());
    }

    @Test
    void neobaveznaStavkaPromijenjenaUObaveznuPrebacujePrijavuUNeedsInfo() {
        ApplicationRequirement requirement = requirement("Poveznica", RequirementType.LINK, 0);
        requirement.updateDetails("Poveznica", RequirementType.LINK, (short) 1, false, (short) 0);
        Application application = application(ApplicationStatus.UNDER_REVIEW);
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of(application));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(requirement), List.of(requirement));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(applicationItems.findAllByApplication_IdIn(anyCollection())).thenReturn(List.of());

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                new RequirementInput(requirement.getId(), "Poveznica", RequirementType.LINK, 1, true))));

        assertThat(result.affectedApplications()).isEqualTo(1);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.NEEDS_INFO);
    }

    @Test
    void smanjenMaxCountPrebacujePrijavuKojaImaPrevišePrilogaUNeedsInfo() {
        ApplicationRequirement requirement = requirement("Djela", RequirementType.TEXT, 0);
        requirement.updateDetails("Djela", RequirementType.TEXT, (short) 2, false, (short) 0);
        Application application = application(ApplicationStatus.UNDER_REVIEW);
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of(application));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(requirement), List.of(requirement));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(applicationItems.findAllByApplication_IdIn(anyCollection())).thenReturn(List.of(
                ApplicationItem.ofText(application, requirement, "Jedan", (short) 0),
                ApplicationItem.ofText(application, requirement, "Dva", (short) 1)));

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                new RequirementInput(requirement.getId(), "Djela", RequirementType.TEXT, 1, false))));

        assertThat(result.affectedApplications()).isEqualTo(1);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.NEEDS_INFO);
        assertThat(application.getStatusMessage()).contains("priloženo 2", "najviše 1");
    }

    @Test
    void promjenaVrsteBrišeOdgovoreIProvjeravaNoviObavezniZahtjev() {
        ApplicationRequirement requirement = requirement("Prilog", RequirementType.PDF, 0);
        Application application = application(ApplicationStatus.SUBMITTED);
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of(application));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(requirement), List.of(requirement));
        when(requirements.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(applicationItems.findAllByApplication_IdIn(anyCollection())).thenReturn(List.of());

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of(
                new RequirementInput(requirement.getId(), "Prilog", RequirementType.TEXT, 1, true))));

        verify(applicationItems).deleteAllByRequirementIdIn(List.of(requirement.getId()));
        assertThat(result.affectedApplications()).isEqualTo(1);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.NEEDS_INFO);
    }

    @Test
    void brisanjeZahtjevaNePrebacujePrijavuUNeedsInfo() {
        ApplicationRequirement requirement = requirement("Uvjet", RequirementType.TEXT, 0);
        Application application = application(ApplicationStatus.SUBMITTED);
        when(applications.findAllByOpportunity_IdAndStatusInForUpdate(eq(OPPORTUNITY_ID), anyCollection()))
                .thenReturn(List.of(application));
        when(requirements.findAllByOpportunity_IdOrderByPositionAsc(OPPORTUNITY_ID))
                .thenReturn(List.of(requirement), List.of());

        var result = service.replace(OPPORTUNITY_ID, new RequirementsUpdate(List.of()));

        assertThat(result.affectedApplications()).isZero();
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        verify(statusService, never()).recordTransition(any(), any(), any(), any());
    }

    private RequirementInput input(String label, RequirementType type, int maxCount) {
        return new RequirementInput(null, label, type, maxCount, true);
    }

    private Application application(ApplicationStatus status) {
        Application application = Application.create(opportunity,
                TestUsers.user(UUID.randomUUID(), "artist", "artist@test.hr", UserRole.ARTIST, UserStatus.ACTIVE));
        ReflectionTestUtils.setField(application, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(application, "status", status);
        return application;
    }

    private ApplicationRequirement requirement(String label, RequirementType type, int position) {
        ApplicationRequirement requirement = ApplicationRequirement.create(opportunity, label, type,
                (short) 1, true, (short) position);
        ReflectionTestUtils.setField(requirement, "id", UUID.randomUUID());
        return requirement;
    }
}
