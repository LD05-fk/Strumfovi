package hr.fer.artconnect.artwork.service;

import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkVisibility;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.auth.service.VisibilityPolicy;
import org.springframework.stereotype.Component;

@Component
public class ArtworkVisibilityPolicy {
    public boolean canViewArtist(User artist, User viewer) {
        // Blokiranog umjetnika vidi samo administrator, neovisno o pravilima portfolija.
        if (artist.getRole() != UserRole.ARTIST || !VisibilityPolicy.canViewAuthor(artist, viewer)) {
            return false;
        }
        return VisibilityPolicy.isOwnerOrAdministrator(artist, viewer) || artist.getStatus() == UserStatus.ACTIVE;
    }

    public boolean canViewArtwork(Artwork artwork, User viewer) {
        User artist = artwork.getArtist();
        if (!canViewArtist(artist, viewer)
                || !VisibilityPolicy.canViewContent(artist, artwork.isHiddenByAdmin(), viewer)) {
            return false;
        }
        return VisibilityPolicy.isOwnerOrAdministrator(artist, viewer)
                || artwork.getVisibility() == ArtworkVisibility.PUBLIC;
    }

    public boolean canViewAllArtworks(User artist, User viewer) {
        return VisibilityPolicy.isOwnerOrAdministrator(artist, viewer);
    }
}
