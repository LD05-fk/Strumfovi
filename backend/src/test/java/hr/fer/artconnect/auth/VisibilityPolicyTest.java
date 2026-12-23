package hr.fer.artconnect.auth;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.auth.service.VisibilityPolicy;
import hr.fer.artconnect.support.TestUsers;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VisibilityPolicyTest {
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-22T10:00:00+01:00");
    private static final User ANONYMOUS = null;

    private final User owner = user(UserRole.ARTIST);
    private final User otherArtist = user(UserRole.ARTIST);
    private final User organizer = user(UserRole.ORGANIZER);
    private final User admin = user(UserRole.ADMIN);

    @Test
    void neskriveniSadrzajAktivnogAutoraVideSvi() {
        for (User viewer : new User[] {ANONYMOUS, otherArtist, organizer, owner, admin}) {
            assertThat(VisibilityPolicy.canViewAuthor(owner, viewer)).as("autor za %s", role(viewer)).isTrue();
            assertThat(VisibilityPolicy.canViewContent(owner, false, viewer))
                    .as("sadržaj za %s", role(viewer)).isTrue();
        }
    }

    @Test
    void skriveniSadrzajVideSamoVlasnikIAdministrator() {
        for (User viewer : new User[] {ANONYMOUS, otherArtist, organizer}) {
            assertThat(VisibilityPolicy.canViewContent(owner, true, viewer)).as(role(viewer)).isFalse();
        }
        assertThat(VisibilityPolicy.canViewContent(owner, true, owner)).isTrue();
        assertThat(VisibilityPolicy.canViewContent(owner, true, admin)).isTrue();
    }

    @Test
    void sadrzajBlokiranogKorisnikaVideSamoAdministratorPaNiVlasnik() {
        owner.block(NOW);

        for (User viewer : new User[] {ANONYMOUS, otherArtist, organizer, owner}) {
            assertThat(VisibilityPolicy.canViewAuthor(owner, viewer)).as("autor za %s", role(viewer)).isFalse();
            for (boolean hidden : new boolean[] {false, true}) {
                assertThat(VisibilityPolicy.canViewContent(owner, hidden, viewer))
                        .as("sadržaj (hidden=%s) za %s", hidden, role(viewer)).isFalse();
            }
        }
        assertThat(VisibilityPolicy.canViewAuthor(owner, admin)).isTrue();
        assertThat(VisibilityPolicy.canViewContent(owner, false, admin)).isTrue();
        assertThat(VisibilityPolicy.canViewContent(owner, true, admin)).isTrue();
    }

    @Test
    void odblokiranjemSadrzajPonovnoPostajeVidljivAliSkriveniOstajeSkriven() {
        owner.block(NOW);
        owner.unblock();

        assertThat(VisibilityPolicy.canViewContent(owner, false, ANONYMOUS)).isTrue();
        assertThat(VisibilityPolicy.canViewContent(owner, false, otherArtist)).isTrue();
        // Odblokiranje ne poništava skrivanje: to je zasebna administratorska odluka.
        assertThat(VisibilityPolicy.canViewContent(owner, true, ANONYMOUS)).isFalse();
        assertThat(VisibilityPolicy.canViewContent(owner, true, owner)).isTrue();
    }

    @Test
    void administratorJeSamoKorisnikSUlogomAdmin() {
        assertThat(VisibilityPolicy.isAdministrator(ANONYMOUS)).isFalse();
        assertThat(VisibilityPolicy.isAdministrator(organizer)).isFalse();
        assertThat(VisibilityPolicy.isAdministrator(admin)).isTrue();
        assertThat(VisibilityPolicy.isOwnerOrAdministrator(owner, ANONYMOUS)).isFalse();
        assertThat(VisibilityPolicy.isOwnerOrAdministrator(owner, otherArtist)).isFalse();
    }

    private static String role(User viewer) {
        return viewer == null ? "anonimnog" : viewer.getRole().name();
    }

    private static User user(UserRole role) {
        UUID id = UUID.randomUUID();
        return TestUsers.user(id, "sub-" + id, id + "@test", role, UserStatus.ACTIVE);
    }
}
