package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkImage;
import hr.fer.artconnect.artwork.domain.ArtworkImageRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Slike svih priloženih djela prijave jednim upitom, grupirane po djelu. */
@Component
public class ApplicationArtworkImages {
    private final ArtworkImageRepository artworkImages;

    public ApplicationArtworkImages(ArtworkImageRepository artworkImages) {
        this.artworkImages = artworkImages;
    }

    public Map<UUID, List<ArtworkImage>> of(List<ApplicationItem> items) {
        List<UUID> artworkIds = items.stream().map(ApplicationItem::getArtwork).filter(Objects::nonNull)
                .map(Artwork::getId).distinct().toList();
        if (artworkIds.isEmpty()) {
            return Map.of();
        }
        return artworkImages.findAllWithFileByArtworkIds(artworkIds).stream()
                .collect(Collectors.groupingBy(image -> image.getArtwork().getId()));
    }
}
