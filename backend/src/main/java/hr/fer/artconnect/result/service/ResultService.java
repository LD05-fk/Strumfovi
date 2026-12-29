package hr.fer.artconnect.result.service;

import hr.fer.artconnect.application.domain.ApplicationRepository;
import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.opportunity.service.OpportunityVisibilityPolicy;
import hr.fer.artconnect.result.domain.OpportunityResult;
import hr.fer.artconnect.result.domain.OpportunityResultRepository;
import hr.fer.artconnect.result.domain.Participation;
import hr.fer.artconnect.result.domain.ParticipationRepository;
import hr.fer.artconnect.result.event.ResultsPublishedEvent;
import hr.fer.artconnect.result.web.Results;
import hr.fer.artconnect.result.web.ResultsInput;
import java.text.Collator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ResultService {
    private static final Logger log = LoggerFactory.getLogger(ResultService.class);

    private final OpportunityRepository opportunities;
    private final OpportunityResultRepository results;
    private final ParticipationRepository participations;
    private final ApplicationRepository applications;
    private final UserRepository users;
    private final CurrentUserProvider currentUser;
    private final OpportunityVisibilityPolicy visibility;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ResultService(OpportunityRepository opportunities, OpportunityResultRepository results,
            ParticipationRepository participations, ApplicationRepository applications, UserRepository users,
            CurrentUserProvider currentUser, OpportunityVisibilityPolicy visibility,
            ApplicationEventPublisher events, @Qualifier("geocodingClock") Clock clock) {
        this.opportunities = opportunities;
        this.results = results;
        this.participations = participations;
        this.applications = applications;
        this.users = users;
        this.currentUser = currentUser;
        this.visibility = visibility;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public Results publish(UUID opportunityId, ResultsInput input) {
        Opportunity opportunity = opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(ResultService::notFound);
        User organizer = currentUser.getCurrentUser();
        if (organizer.getStatus() == UserStatus.ONBOARDING) {
            throw new ApiException(ErrorCode.ONBOARDING_REQUIRED, "Potrebno je odabrati ulogu.");
        }
        if (!opportunity.getOrganizer().getId().equals(organizer.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Možete objaviti rezultate samo za vlastite prilike.");
        }

        OpportunityStatus status = opportunity.getStatus();
        if (status != OpportunityStatus.SELECTION && status != OpportunityStatus.FINISHED) {
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Objaviti rezultate možete samo tijekom odabira ili ispraviti završene rezultate.");
        }

        OpportunityResult result = results.findById(opportunityId).orElse(null);
        boolean firstPublication = status == OpportunityStatus.SELECTION && result == null;
        boolean correction = status == OpportunityStatus.FINISHED && result != null;
        if (!firstPublication && !correction) {
            log.warn("Nedosljedno stanje rezultata prilike {} (status={}, rezultatPostoji={})",
                    opportunityId, status, result != null);
            throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
                    "Stanje objave rezultata nije usklađeno sa statusom prilike.");
        }

        validateUniqueParticipants(input.participants());
        List<ResultsInput.ParticipantInput> requested = input.participants();
        Set<UUID> acceptedArtistIds = requested.isEmpty() ? Set.of()
                : new HashSet<>(applications.findAcceptedArtistIds(opportunityId,
                        requested.stream().map(ResultsInput.ParticipantInput::artistId).toList()));
        Map<UUID, User> artists = requested.isEmpty() ? Map.of()
                : users.findAllById(requested.stream()
                        .map(ResultsInput.ParticipantInput::artistId).distinct().toList()).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<FieldIssue> invalidArtists = new ArrayList<>();
        for (int i = 0; i < requested.size(); i++) {
            UUID artistId = requested.get(i).artistId();
            User artist = artists.get(artistId);
            if (!acceptedArtistIds.contains(artistId) || artist == null
                    || artist.getStatus() == UserStatus.DELETED) {
                invalidArtists.add(new FieldIssue("participants[" + i + "].artistId",
                        "Umjetnik mora imati prihvaćenu prijavu i aktivan korisnički račun."));
            }
        }
        if (!invalidArtists.isEmpty()) {
            throw new ApiException(ErrorCode.PARTICIPANT_NOT_ACCEPTED,
                    "Jedan ili više odabranih umjetnika nemaju prihvaćenu prijavu.", invalidArtists);
        }

        OffsetDateTime now = OffsetDateTime.now(clock);
        if (firstPublication) {
            result = OpportunityResult.publish(opportunity, input.announcement(), now);
            results.save(result);
            for (ResultsInput.ParticipantInput participant : requested) {
                participations.save(Participation.create(opportunity, artists.get(participant.artistId()),
                        rank(participant)));
            }
            opportunity.changeStatus(OpportunityStatus.FINISHED, now);
        } else {
            correct(opportunityId, result, input.announcement(), requested, artists, now);
        }
        opportunity.markUpdated(now);
        results.flush();
        publishAfterCommit(opportunityId);
        return toResults(result, participantsForResponse(requested, artists));
    }

    @Transactional(readOnly = true)
    public Results get(UUID opportunityId) {
        Opportunity opportunity = opportunities.findById(opportunityId)
                .orElseThrow(ResultService::notFound);
        User viewer = currentUser.getOptionalCurrentUser().orElse(null);
        if (!visibility.canView(opportunity, viewer)) {
            throw notFound();
        }
        OpportunityResult result = results.findById(opportunityId).orElseThrow(ResultService::notFound);
        return toResults(result, participations.findAllByOpportunity_Id(opportunityId).stream()
                .map(this::toParticipant).sorted(participantOrder()).toList());
    }

    private void correct(UUID opportunityId, OpportunityResult result, String announcement,
            List<ResultsInput.ParticipantInput> requested, Map<UUID, User> artists, OffsetDateTime now) {
        result.correct(announcement, now);
        Map<UUID, Participation> existing = participations.findAllByOpportunity_Id(opportunityId).stream()
                .collect(Collectors.toMap(participation -> participation.getArtist().getId(), Function.identity()));
        Set<UUID> requestedIds = requested.stream()
                .map(ResultsInput.ParticipantInput::artistId).collect(Collectors.toSet());
        List<Participation> removed = existing.entrySet().stream()
                .filter(entry -> !requestedIds.contains(entry.getKey()))
                .map(Map.Entry::getValue).toList();
        if (!removed.isEmpty()) {
            participations.deleteAll(removed);
        }

        Map<UUID, Short> requestedRanks = new HashMap<>();
        requested.forEach(participant -> requestedRanks.put(participant.artistId(), rank(participant)));
        List<Participation> rankChanges = existing.entrySet().stream()
                .filter(entry -> requestedRanks.containsKey(entry.getKey()))
                .map(Map.Entry::getValue)
                .filter(participation -> !Objects.equals(participation.getResultRank(),
                        requestedRanks.get(participation.getArtist().getId())))
                .toList();
        rankChanges.forEach(participation -> participation.changeRank(null));
        participations.flush();

        for (ResultsInput.ParticipantInput participant : requested) {
            Participation current = existing.get(participant.artistId());
            if (current == null) {
                participations.save(Participation.create(
                        result.getOpportunity(), artists.get(participant.artistId()), rank(participant)));
            } else {
                current.changeRank(rank(participant));
            }
        }
    }

    private List<Results.Participant> participantsForResponse(
            List<ResultsInput.ParticipantInput> requested, Map<UUID, User> artists) {
        return requested.stream()
                .map(participant -> new Results.Participant(userSummary(artists.get(participant.artistId())),
                        participant.rank()))
                .sorted(participantOrder())
                .toList();
    }

    private Results.Participant toParticipant(Participation participation) {
        User artist = participation.getArtist();
        return new Results.Participant(userSummary(artist), participation.getResultRank() == null
                ? null : participation.getResultRank().intValue());
    }

    private static Results.UserSummary userSummary(User user) {
        boolean deleted = user.getStatus() == UserStatus.DELETED;
        return new Results.UserSummary(user.getId(),
                deleted ? "Obrisani korisnik" : user.getDisplayName(),
                deleted ? null : user.getAvatarUrl(), deleted);
    }

    private static Results toResults(OpportunityResult result, List<Results.Participant> participants) {
        return new Results(result.getOpportunityId(), result.getAnnouncement(), result.getPublishedAt(),
                result.getUpdatedAt(), participants);
    }

    private static Comparator<Results.Participant> participantOrder() {
        // Hrvatska abeceda (č iza c, ž iza z). Nova instanca jer Collator sinkronizira usporedbe među dretvama.
        Collator croatian = Collator.getInstance(Locale.forLanguageTag("hr"));
        return Comparator.comparing(Results.Participant::rank, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(participant -> participant.artist().displayName(), croatian)
                .thenComparing(participant -> participant.artist().id());
    }

    private static Short rank(ResultsInput.ParticipantInput participant) {
        return participant.rank() == null ? null : participant.rank().shortValue();
    }

    private static void validateUniqueParticipants(List<ResultsInput.ParticipantInput> participants) {
        Map<UUID, Integer> firstArtistIndex = new HashMap<>();
        Map<Integer, Integer> firstRankIndex = new HashMap<>();
        List<FieldIssue> issues = new ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            ResultsInput.ParticipantInput participant = participants.get(i);
            Integer previousArtist = firstArtistIndex.putIfAbsent(participant.artistId(), i);
            if (previousArtist != null) {
                issues.add(new FieldIssue("participants[" + i + "].artistId",
                        "Umjetnik se ne smije ponavljati."));
            }
            if (participant.rank() != null) {
                Integer previousRank = firstRankIndex.putIfAbsent(participant.rank(), i);
                if (previousRank != null) {
                    issues.add(new FieldIssue("participants[" + i + "].rank",
                            "Plasman se ne smije ponavljati."));
                }
            }
        }
        if (!issues.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Popis sudionika nije ispravan.", issues);
        }
    }

    private void publishAfterCommit(UUID opportunityId) {
        ResultsPublishedEvent event = new ResultsPublishedEvent(opportunityId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                events.publishEvent(event);
            }
        });
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND, "Prilika ili rezultati nisu pronađeni.");
    }
}
