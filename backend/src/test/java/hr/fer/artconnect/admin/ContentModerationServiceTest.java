package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.admin.service.ContentModerationService;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.artwork.domain.ArtworkVisibility;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Location;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import hr.fer.artconnect.opportunity.domain.OpportunityStatus;
import hr.fer.artconnect.support.TestUsers;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

class ContentModerationServiceTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-15T10:00:00+01:00");
    private static final OffsetDateTime LATER = NOW.plusHours(2);
    private final UUID contentId = UUID.randomUUID();
    private final OpportunityRepository opportunities = mock(OpportunityRepository.class);
    private final ArtworkRepository artworks = mock(ArtworkRepository.class);
    private final ContentModerationService service = serviceAt(NOW);
    // Ista spremišta, kasniji sat: ponovljeni poziv ne smije prepisati prvo vrijeme.
    private final ContentModerationService laterService = serviceAt(LATER);

    @Test
    void skrivanjeIVracanjePrilikeNeMijenjajuStatusNiObjavu() {
        Opportunity opportunity = openOpportunity();
        when(opportunities.findByIdForUpdate(contentId)).thenReturn(Optional.of(opportunity));

        service.hideOpportunity(contentId);
        assertThat(opportunity.isHiddenByAdmin()).isTrue();
        assertThat(opportunity.getHiddenAt()).isEqualTo(NOW);
        assertThat(opportunity.getUpdatedAt()).isEqualTo(NOW);

        laterService.restoreOpportunity(contentId);
        assertThat(opportunity.isHiddenByAdmin()).isFalse();
        assertThat(opportunity.getHiddenAt()).isNull();
        assertThat(opportunity.getUpdatedAt()).isEqualTo(LATER);

        assertThat(opportunity.getStatus()).isEqualTo(OpportunityStatus.OPEN);
        assertThat(opportunity.getPublishedAt()).isEqualTo(NOW.minusDays(1));
        assertThat(opportunity.isArchived()).isFalse();
    }

    @Test
    void ponovljenoSkrivanjeIVracanjePrilikeNistaNeMijenjaju() {
        Opportunity opportunity = openOpportunity();
        when(opportunities.findByIdForUpdate(contentId)).thenReturn(Optional.of(opportunity));

        service.hideOpportunity(contentId);
        laterService.hideOpportunity(contentId);
        assertThat(opportunity.isHiddenByAdmin()).isTrue();
        assertThat(opportunity.getHiddenAt()).isEqualTo(NOW);
        assertThat(opportunity.getUpdatedAt()).isEqualTo(NOW);

        // Vraćanje prilike koja nije skrivena ne osvježava ni updated_at.
        Opportunity visible = openOpportunity();
        when(opportunities.findByIdForUpdate(contentId)).thenReturn(Optional.of(visible));
        laterService.restoreOpportunity(contentId);
        assertThat(visible.isHiddenByAdmin()).isFalse();
        assertThat(visible.getUpdatedAt()).isEqualTo(NOW.minusDays(1));
    }

    @ParameterizedTest
    @EnumSource(ArtworkVisibility.class)
    void djeloNakonVracanjaZadrzavaVidljivostIzPrijeSkrivanja(ArtworkVisibility visibility) {
        Artwork artwork = artwork(visibility);
        when(artworks.findByIdForUpdate(contentId)).thenReturn(Optional.of(artwork));

        service.hideArtwork(contentId);
        laterService.hideArtwork(contentId);
        assertThat(artwork.isHiddenByAdmin()).isTrue();
        assertThat(artwork.getHiddenAt()).isEqualTo(NOW);
        assertThat(artwork.getUpdatedAt()).isEqualTo(NOW);
        assertThat(artwork.getVisibility()).isEqualTo(visibility);

        laterService.restoreArtwork(contentId);
        laterService.restoreArtwork(contentId);
        assertThat(artwork.isHiddenByAdmin()).isFalse();
        assertThat(artwork.getHiddenAt()).isNull();
        assertThat(artwork.getUpdatedAt()).isEqualTo(LATER);
        assertThat(artwork.getVisibility()).isEqualTo(visibility);
    }

    @Test
    void nepostojecaPrilikaIliDjeloDajuNotFound() {
        when(opportunities.findByIdForUpdate(contentId)).thenReturn(Optional.empty());
        when(artworks.findByIdForUpdate(contentId)).thenReturn(Optional.empty());

        assertNotFound(() -> service.hideOpportunity(contentId), "Prilika nije pronađena.");
        assertNotFound(() -> service.restoreOpportunity(contentId), "Prilika nije pronađena.");
        assertNotFound(() -> service.hideArtwork(contentId), "Djelo nije pronađeno.");
        assertNotFound(() -> service.restoreArtwork(contentId), "Djelo nije pronađeno.");
    }

    private ContentModerationService serviceAt(OffsetDateTime time) {
        return new ContentModerationService(opportunities, artworks, Clock.fixed(time.toInstant(), time.getOffset()));
    }

    private Opportunity openOpportunity() {
        var organizer = TestUsers.user(UUID.randomUUID(), null, "org@example.test", UserRole.ORGANIZER,
                UserStatus.ACTIVE);
        var opportunity = Opportunity.create(organizer, null, Set.of(), "Izložba", "Opis", NOW.plusDays(5),
                null, null, Location.online("https://example.test"), null, null, NOW.minusDays(2));
        opportunity.changeStatus(OpportunityStatus.OPEN, NOW.minusDays(1));
        return opportunity;
    }

    private Artwork artwork(ArtworkVisibility visibility) {
        var artist = TestUsers.user(UUID.randomUUID(), null, "umjetnik@example.test", UserRole.ARTIST,
                UserStatus.ACTIVE);
        Artwork artwork = Artwork.create(artist, "Djelo", (short) 2024, "Ulje", null, null, visibility);
        // Vrijeme koje bi pri spremanju postavio @PrePersist.
        ReflectionTestUtils.setField(artwork, "updatedAt", NOW.minusDays(1));
        return artwork;
    }

    private static void assertNotFound(Runnable call, String message) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class, error -> {
            assertThat(error.getCode()).isEqualTo(ErrorCode.NOT_FOUND);
            assertThat(error.getMessage()).isEqualTo(message);
        });
    }
}
