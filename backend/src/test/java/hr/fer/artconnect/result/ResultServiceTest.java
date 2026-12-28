package hr.fer.artconnect.result;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.domain.OpportunityType;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.opportunity.service.OpportunityVisibilityPolicy;
import hr.fer.artconnect.result.domain.OpportunityResult;
import hr.fer.artconnect.result.domain.OpportunityResultRepository;
import hr.fer.artconnect.result.domain.Participation;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import hr.fer.artconnect.result.event.ResultsPublishedEvent;
import hr.fer.artconnect.result.service.ResultService;
import hr.fer.artconnect.result.web.Results;
import hr.fer.artconnect.result.web.ResultsInput;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ResultServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-28T10:00:00Z");
    private static final UUID OPPORTUNITY_ID = UUID.randomUUID();

    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final OpportunityResultRepository results = mock(OpportunityResultRepository.class);
    private final ParticipationRepository participations = mock(ParticipationRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final hr.fer.artconnect.auth.domain.UserRepository users =
            mock(hr.fer.artconnect.auth.domain.UserRepository.class);
    private final CurrentUserProvider currentUser = mock(CurrentUserProvider.class);
    private final OpportunityVisibilityPolicy visibility = mock(OpportunityVisibilityPolicy.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final Clock clock = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);

    private final ResultService service = new ResultService(opportunities, results, participations,
            applications, users, currentUser, visibility, events, clock);

    private User organizer;
    private Opportunity opportunity;

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        organizer = TestUsers.user(UUID.randomUUID(), "organizer", "organizer@test.hr",
                UserRole.ORGANIZER, UserStatus.ACTIVE);
        opportunity = opportunity(OpportunityStatus.SELECTION);
        when(opportunities.findByIdForUpdate(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(currentUser.getCurrentUser()).thenReturn(organizer);
        when(results.findById(OPPORTUNITY_ID)).thenReturn(Optional.empty());
        when(results.save(any(OpportunityResult.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void clearTransactionSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void prvaObjavaSpremaSudionikePrebacujeUFinishedIObjavljujeDogadajNakonCommita() {
        User artist = artist("Ana");
        accept(artist);
        when(users.findAllById(List.of(artist.getId()))).thenReturn(List.of(artist));
        when(participations.findAllByOpportunity_Id(OPPORTUNITY_ID)).thenReturn(List.of());

        Results response = service.publish(OPPORTUNITY_ID,
                new ResultsInput("Objava", List.of(new ResultsInput.ParticipantInput(artist.getId(), 1))));

        assertThat(opportunity.getStatus()).isEqualTo(OpportunityStatus.FINISHED);
        assertThat(opportunity.getUpdatedAt()).isEqualTo(NOW);
        assertThat(response.announcement()).isEqualTo("Objava");
        assertThat(response.publishedAt()).isEqualTo(NOW);
        assertThat(response.updatedAt()).isEqualTo(NOW);
        assertThat(response.participants()).extracting(Results.Participant::rank).containsExactly(1);
        verify(results).save(any(OpportunityResult.class));
        verify(participations).save(any(Participation.class));
        verify(events, never()).publishEvent(any(ResultsPublishedEvent.class));

        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        verify(events).publishEvent(new ResultsPublishedEvent(OPPORTUNITY_ID));
    }

    @Test
    void ispravakMozeZamijenitiPlasmaneIzbrisatiIDodatiSudionika() {
        opportunity.changeStatus(OpportunityStatus.FINISHED, NOW.minusDays(2));
        User first = artist("Ana");
        User second = artist("Borna");
        User removed = artist("Cvita");
        User added = artist("Dora");
        OpportunityResult result = OpportunityResult.publish(opportunity, "Stara objava", NOW.minusDays(1));
        Participation firstParticipation = participation(first, 1);
        Participation secondParticipation = participation(second, 2);
        Participation removedParticipation = participation(removed, 3);
        when(results.findById(OPPORTUNITY_ID)).thenReturn(Optional.of(result));
        when(participations.findAllByOpportunity_Id(OPPORTUNITY_ID))
                .thenReturn(List.of(firstParticipation, secondParticipation, removedParticipation));
        when(applications.findAcceptedArtistIds(OPPORTUNITY_ID,
                List.of(first.getId(), second.getId(), added.getId())))
                .thenReturn(List.of(first.getId(), second.getId(), added.getId()));
        when(users.findAllById(List.of(first.getId(), second.getId(), added.getId())))
                .thenReturn(List.of(first, second, added));

        Results response = service.publish(OPPORTUNITY_ID, new ResultsInput("Ispravljena objava", List.of(
                new ResultsInput.ParticipantInput(first.getId(), 2),
                new ResultsInput.ParticipantInput(second.getId(), 1),
                new ResultsInput.ParticipantInput(added.getId(), null))));

        assertThat(result.getAnnouncement()).isEqualTo("Ispravljena objava");
        assertThat(result.getPublishedAt()).isEqualTo(NOW.minusDays(1));
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
        assertThat(firstParticipation.getResultRank()).isEqualTo((short) 2);
        assertThat(secondParticipation.getResultRank()).isEqualTo((short) 1);
        verify(participations).deleteAll(List.of(removedParticipation));
        verify(participations).save(any(Participation.class));
        verify(participations).flush();
        assertThat(response.participants()).extracting(Results.Participant::rank)
                .containsExactly(1, 2, null);
    }

    @ParameterizedTest
    @EnumSource(value = OpportunityStatus.class, names = {"PREPARATION", "OPEN", "CLOSED"})
    void statusiIzvanSelectionIFinishedNeMijenjajuPodatke(OpportunityStatus status) {
        opportunity.changeStatus(status, NOW);

        assertThatThrownBy(() -> service.publish(OPPORTUNITY_ID, new ResultsInput("Objava", List.of())))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).getCode())
                .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);

        verify(results, never()).save(any(OpportunityResult.class));
        verify(participations, never()).save(any(Participation.class));
        assertThat(opportunity.getStatus()).isEqualTo(status);
    }

    @Test
    void umjetnikBezPrihvacenePrijaveIDeletedRacunOdbijajuPopisBezIzmjena() {
        User notAccepted = artist("Nika");
        User deleted = TestUsers.user(UUID.randomUUID(), "deleted", "deleted@test.hr",
                UserRole.ARTIST, UserStatus.DELETED);
        when(applications.findAcceptedArtistIds(OPPORTUNITY_ID, List.of(notAccepted.getId(), deleted.getId())))
                .thenReturn(List.of(deleted.getId()));
        when(users.findAllById(List.of(notAccepted.getId(), deleted.getId())))
                .thenReturn(List.of(notAccepted, deleted));

        assertThatThrownBy(() -> service.publish(OPPORTUNITY_ID, new ResultsInput("Objava", List.of(
                new ResultsInput.ParticipantInput(notAccepted.getId(), null),
                new ResultsInput.ParticipantInput(deleted.getId(), null)))))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo(ErrorCode.PARTICIPANT_NOT_ACCEPTED);
                    assertThat(exception.getDetails()).extracting(hr.fer.artconnect.common.FieldIssue::field)
                            .containsExactly("participants[0].artistId", "participants[1].artistId");
                });

        verify(results, never()).save(any(OpportunityResult.class));
        verify(participations, never()).save(any(Participation.class));
        assertThat(opportunity.getStatus()).isEqualTo(OpportunityStatus.SELECTION);
    }

    @Test
    void nekonzistentnoStanjeOdbijaIspravakBezSpremanja() {
        opportunity.changeStatus(OpportunityStatus.FINISHED, NOW);

        assertThatThrownBy(() -> service.publish(OPPORTUNITY_ID, new ResultsInput("Objava", List.of())))
                .isInstanceOfSatisfying(ApiException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));

        verify(results, never()).save(any(OpportunityResult.class));
        verify(participations, never()).save(any(Participation.class));
    }

    @Test
    void dohvacaSudionikePoPlasmanuZatimImenuIUkljucujeObrisaneKorisnike() {
        User ranked = artist("Zora");
        User firstUnranked = artist("Ana");
        User secondUnranked = artist("Borna");
        User deleted = TestUsers.user(UUID.randomUUID(), "deleted", "deleted@test.hr",
                UserRole.ARTIST, UserStatus.DELETED);
        when(opportunities.findById(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(visibility.canView(opportunity, null)).thenReturn(true);
        when(results.findById(OPPORTUNITY_ID))
                .thenReturn(Optional.of(OpportunityResult.publish(opportunity, "Objava", NOW)));
        when(participations.findAllByOpportunity_Id(OPPORTUNITY_ID)).thenReturn(List.of(
                participation(secondUnranked, null), participation(ranked, 1),
                participation(deleted, null), participation(firstUnranked, null)));

        Results response = service.get(OPPORTUNITY_ID);

        assertThat(response.participants()).extracting(item -> item.artist().displayName())
                .containsExactly("Zora", "Ana", "Borna", "Obrisani korisnik");
        assertThat(response.participants().getLast().artist().deleted()).isTrue();
        assertThat(response.participants().getLast().artist().avatarUrl()).isNull();
    }

    @Test
    void sudionikeBezPlasmanaSlazePoHrvatskojAbecedi() {
        when(opportunities.findById(OPPORTUNITY_ID)).thenReturn(Optional.of(opportunity));
        when(visibility.canView(opportunity, null)).thenReturn(true);
        when(results.findById(OPPORTUNITY_ID))
                .thenReturn(Optional.of(OpportunityResult.publish(opportunity, "Objava", NOW)));
        when(participations.findAllByOpportunity_Id(OPPORTUNITY_ID)).thenReturn(List.of(
                participation(artist("Željka"), null), participation(artist("Zoran"), null),
                participation(artist("Čedomir"), null), participation(artist("Cvita"), null),
                participation(artist("ana"), null)));

        assertThat(service.get(OPPORTUNITY_ID).participants()).extracting(item -> item.artist().displayName())
                .containsExactly("ana", "Cvita", "Čedomir", "Zoran", "Željka");
    }

    private void accept(User artist) {
        when(applications.findAcceptedArtistIds(OPPORTUNITY_ID, List.of(artist.getId())))
                .thenReturn(List.of(artist.getId()));
    }

    private User artist(String name) {
        User artist = TestUsers.user(UUID.randomUUID(), name, name + "@test.hr",
                UserRole.ARTIST, UserStatus.ACTIVE);
        ReflectionTestUtils.setField(artist, "displayName", name);
        return artist;
    }

    private Opportunity opportunity(OpportunityStatus status) {
        OpportunityType type = new OpportunityType();
        type.update("test", "Test", true, (short) 0);
        Opportunity result = Opportunity.create(organizer, type, java.util.Set.of(), "Prilika", "Opis",
                NOW.plusDays(1), null, null, Location.online("https://example.org"), null, null, NOW);
        ReflectionTestUtils.setField(result, "id", OPPORTUNITY_ID);
        result.changeStatus(status, NOW);
        return result;
    }

    private Participation participation(User artist, Integer rank) {
        return Participation.create(opportunity, artist, rank == null ? null : rank.shortValue());
    }
}
