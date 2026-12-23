package hr.fer.artconnect.auth.service;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;

/**
 * Jedinstveno pravilo vidljivosti sadržaja nakon administratorskih radnji (blokiranje i skrivanje).
 *
 * <ul>
 *   <li>Sadržaj blokiranog korisnika (profil, portfolio, djela, slike djela, prilike) vidi samo
 *       administrator.</li>
 *   <li>Sadržaj koji je administrator sakrio ({@code hidden_by_admin}) vide samo njegov vlasnik i
 *       administrator.</li>
 * </ul>
 *
 * Pravilo se računa iz trenutačnog stanja pri svakom zahtjevu, pa sadržaj odblokiranog korisnika
 * odmah ponovno postaje vidljiv. Pravila pojedinih modula (status i arhiviranost prilike, privatna
 * djela, aktivan umjetnik) dodaju se na ovo pravilo i ne mogu ga zaobići. Javna pretraga prilika
 * isto pravilo izražava SQL uvjetima u {@code OpportunitySearchRepository}.
 */
public final class VisibilityPolicy {
    private VisibilityPolicy() {}

    /** Smije li pozivatelj vidjeti sadržaj autora: blokiranog autora vidi samo administrator. */
    public static boolean canViewAuthor(User author, User viewer) {
        return author.getStatus() != UserStatus.BLOCKED || isAdministrator(viewer);
    }

    /** Uz pravilo autora, sadržaj skriven od administratora vide samo vlasnik i administrator. */
    public static boolean canViewContent(User owner, boolean hiddenByAdmin, User viewer) {
        return canViewAuthor(owner, viewer) && (!hiddenByAdmin || isOwnerOrAdministrator(owner, viewer));
    }

    public static boolean isOwnerOrAdministrator(User owner, User viewer) {
        return viewer != null && (owner.getId().equals(viewer.getId()) || isAdministrator(viewer));
    }

    public static boolean isAdministrator(User viewer) {
        return viewer != null && viewer.getRole() == UserRole.ADMIN;
    }
}
