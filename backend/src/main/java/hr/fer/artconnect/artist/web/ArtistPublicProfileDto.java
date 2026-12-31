package hr.fer.artconnect.artist.web;

import hr.fer.artconnect.opportunity.web.CatalogRef;
import hr.fer.artconnect.opportunity.web.OrganizerSummary;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Odgovor javnog profila umjetnika. */
public record ArtistPublicProfileDto(
        UUID userId,
        String displayName,
        String avatarUrl,
        String biography,
        String artistStatement,
        List<ArtistProfileDto.CatalogRef> artFields,
        List<ArtistProfileDto.ArtistLink> links,
        List<PastExhibitionDto> pastExhibitions,
        List<Participation> participations) {

    public ArtistPublicProfileDto {
        artFields = List.copyOf(artFields);
        links = List.copyOf(links);
        pastExhibitions = List.copyOf(pastExhibitions);
        participations = List.copyOf(participations);
    }

    /** Sudjelovanje iz objavljenih rezultata prilike. */
    public record Participation(
            UUID opportunityId,
            String opportunityTitle,
            CatalogRef opportunityType,
            OrganizerSummary organizer,
            OffsetDateTime eventStart,
            Integer rank) {}
}
