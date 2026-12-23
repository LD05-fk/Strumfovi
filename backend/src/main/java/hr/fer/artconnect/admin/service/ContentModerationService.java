package hr.fer.artconnect.admin.service;

import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.opportunity.domain.Opportunity;
import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administratorsko skrivanje i vraćanje prilika i djela. Mijenja se samo zastavica
 * {@code hidden_by_admin} s vremenom skrivanja, tko skriveni sadržaj smije vidjeti određuje
 * {@link hr.fer.artconnect.auth.service.VisibilityPolicy}.
 */
@Service
public class ContentModerationService {
    private final OpportunityRepository opportunities;
    private final ArtworkRepository artworks;
    private final Clock clock;

    public ContentModerationService(OpportunityRepository opportunities, ArtworkRepository artworks,
            @Qualifier("zagrebClock") Clock clock) {
        this.opportunities = opportunities;
        this.artworks = artworks;
        this.clock = clock;
    }

    @Transactional
    public void hideOpportunity(UUID opportunityId) {
        findOpportunityForUpdate(opportunityId).hide(OffsetDateTime.now(clock));
    }

    @Transactional
    public void restoreOpportunity(UUID opportunityId) {
        findOpportunityForUpdate(opportunityId).restore(OffsetDateTime.now(clock));
    }

    @Transactional
    public void hideArtwork(UUID artworkId) {
        findArtworkForUpdate(artworkId).hide(OffsetDateTime.now(clock));
    }

    @Transactional
    public void restoreArtwork(UUID artworkId) {
        findArtworkForUpdate(artworkId).restore(OffsetDateTime.now(clock));
    }

    // Zaključavanje retka sprječava da dva istodobna zahtjeva oba zapišu svoje vrijeme skrivanja.
    private Opportunity findOpportunityForUpdate(UUID opportunityId) {
        return opportunities.findByIdForUpdate(opportunityId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Prilika nije pronađena."));
    }

    private Artwork findArtworkForUpdate(UUID artworkId) {
        return artworks.findByIdForUpdate(artworkId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Djelo nije pronađeno."));
    }
}
