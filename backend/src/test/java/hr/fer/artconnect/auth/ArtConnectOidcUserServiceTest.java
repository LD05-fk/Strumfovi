
package hr.fer.artconnect.auth;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRepository;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.support.TestUsers;

@ExtendWith(MockitoExtension.class)
class ArtConnectOidcUserServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    OidcUser oidcUser;

    ArtConnectOidcUserService oidcUserService;

    @BeforeEach
    void setUp() {
        oidcUserService = new ArtConnectOidcUserService(userRepository);
    }

    @Test
    void nepotvrdeniEmailOdbijaPrijavu() {
        when(oidcUser.getEmailVerified()).thenReturn(false);

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> oidcUserService.processOidcUser(oidcUser));

        assertEquals(
                "email_not_verified",
                exception.getError().getErrorCode()
        );

        verify(userRepository, never()).findByGoogleSub(anyString());
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void blokiranaGooglePrijavaPreusmjeravaNaPocetnu() throws Exception {
        User user = TestUsers.user(UUID.randomUUID(), "google-blokirani", "ana@example.com",
                UserRole.ARTIST, UserStatus.BLOCKED);
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-blokirani");
        when(userRepository.findByGoogleSub("google-blokirani")).thenReturn(Optional.of(user));

        var exception = assertThrows(OAuth2AuthenticationException.class,
                () -> oidcUserService.processOidcUser(oidcUser));

        // Istu grešku Spring predaje obradi neuspjele prijave.
        var response = new MockHttpServletResponse();
        new SecurityConfig().handleGoogleLoginFailure(response, exception);
        assertEquals("/?error=USER_BLOCKED", response.getRedirectedUrl());
    }

    @Test
    void postojeciAktivniKorisnikMozeSePrijaviti(){
        // Stvarni entitet, kako bi test provjerio i što updateGoogleProfile upisuje u red.
        UUID userId = UUID.randomUUID();
        User user = TestUsers.user(userId, "google-sub-789", "stari@example.com",
                UserRole.ARTIST, UserStatus.ACTIVE);
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("Ana@Example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-789");
        when(oidcUser.getFullName()).thenReturn("Ana");
        when(oidcUser.getPicture()).thenReturn("https://example.com/ana.png");
        when(userRepository.findByGoogleSub("google-sub-789")).thenReturn(Optional.of(user));
        OffsetDateTime before = OffsetDateTime.now();

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);
        assertEquals(userId, result.getUserId());
        assertEquals("ana@example.com", user.getEmail());
        assertEquals("Ana", user.getDisplayName());
        assertEquals("https://example.com/ana.png", user.getAvatarUrl());
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertNotNull(user.getLastLoginAt());
        assertFalse(user.getLastLoginAt().isBefore(before));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void pozvaniKorisnikSeAktiviraPrvomGooglePrijavom() {
        // Unaprijed stvoreni administrator nema google_sub dok se prvi put ne prijavi.
        UUID userId = UUID.randomUUID();
        User user = TestUsers.user(userId, null, "ana@example.com", UserRole.ADMIN, UserStatus.INVITED);
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-789");
        when(oidcUser.getFullName()).thenReturn("Ana");
        when(oidcUser.getPicture()).thenReturn("https://example.com/ana.png");
        when(userRepository.findByGoogleSub("google-sub-789")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(user));
        OffsetDateTime before = OffsetDateTime.now();

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);
        assertEquals(userId, result.getUserId());
        assertEquals(UserStatus.ACTIVE, result.getStatus());
        assertEquals("ROLE_ADMIN", result.getAuthorities().iterator().next().getAuthority());

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals("google-sub-789", user.getGoogleSub());
        assertEquals("ana@example.com", user.getEmail());
        assertEquals("Ana", user.getDisplayName());
        assertEquals("https://example.com/ana.png", user.getAvatarUrl());
        assertEquals(UserRole.ADMIN, user.getRole());
        assertNotNull(user.getLastLoginAt());
        assertFalse(user.getLastLoginAt().isBefore(before));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void noviGoogleKorisnikDobivaOnboardingStatus() {
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-new");
        when(oidcUser.getFullName()).thenReturn("Ana");
        when(oidcUser.getPicture()).thenReturn("https://example.com/ana.png");

        when(userRepository.findByGoogleSub("google-sub-new")).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.empty());

        User savedUser = mock(User.class);
        UUID savedUserId = UUID.randomUUID();
        when(savedUser.getId()).thenReturn(savedUserId);
        when(savedUser.getStatus()).thenReturn(UserStatus.ONBOARDING);
        when(savedUser.getRole()).thenReturn(null);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);
        assertEquals(savedUserId, result.getUserId());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(captor.capture());

        User newUser = captor.getValue();

        assertEquals("google-sub-new", newUser.getGoogleSub());
        assertEquals("ana@example.com", newUser.getEmail());
        assertEquals("Ana", newUser.getDisplayName());
        assertEquals("https://example.com/ana.png", newUser.getAvatarUrl());
        assertEquals(UserStatus.ONBOARDING, newUser.getStatus());
        assertEquals(null, newUser.getRole());
        assertEquals(null, newUser.getOrganizerApproval());
    }

    @Test
    void postojeciEmailKorisnikaKojiNijePozvanOdbijaPrijavu() {
        User user = mock(User.class);

        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-new");

        when(userRepository.findByGoogleSub("google-sub-new"))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase("ana@example.com"))
                .thenReturn(Optional.of(user));

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> oidcUserService.processOidcUser(oidcUser)
        );

        assertEquals(
                "account_conflict",
                exception.getError().getErrorCode()
        );

        verify(user, never()).activateInvitedGoogleAccount(
                anyString(), anyString(), anyString(), any()
        );
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void nedostajuciEmailOdbijaPrijavu() {
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn(null);

        OAuth2AuthenticationException exception = assertThrows(OAuth2AuthenticationException.class, () -> oidcUserService.processOidcUser(oidcUser));

        assertEquals("email_missing", exception.getError().getErrorCode());

        verify(userRepository, never()).findByGoogleSub(anyString());
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void akoImeNijeDostupnoEmailSeKoristiKaoIme() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-789");
        when(oidcUser.getFullName()).thenReturn(" ");
        when(oidcUser.getPicture()).thenReturn(null);

        when(userRepository.findByGoogleSub("google-sub-789")).thenReturn(Optional.of(user));

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);

        verify(user).updateGoogleProfile("ana@example.com", "ana@example.com", null);
    }

    @Test
    void predugoImeSkracujeSeNa120Znakova() {
        User user = mock(User.class);
        String longName = "A".repeat(150);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("ana@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-789");
        when(oidcUser.getFullName()).thenReturn(longName);
        when(oidcUser.getPicture()).thenReturn(null);

        when(userRepository.findByGoogleSub("google-sub-789")).thenReturn(Optional.of(user));

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);

        verify(user).updateGoogleProfile("ana@example.com", "A".repeat(120), null);
    }

    @Test
    void emailSeNormaliziraUMalaSlova() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(UUID.randomUUID());
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);

        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("Ana.Primjer@Example.COM");
        when(oidcUser.getSubject()).thenReturn("google-sub-789");
        when(oidcUser.getFullName()).thenReturn("Ana");
        when(oidcUser.getPicture()).thenReturn(null);

        when(userRepository.findByGoogleSub("google-sub-789")).thenReturn(Optional.of(user));

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);

        verify(userRepository).findByGoogleSub("google-sub-789");
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());

        verify(user).updateGoogleProfile("ana.primjer@example.com", "Ana", null);
    }
    @Test
    void obrisaniKorisnikBezGoogleSubIEmailaDobivaNoviOnboardingRacun() {
        when(oidcUser.getEmailVerified()).thenReturn(true);
        when(oidcUser.getEmail()).thenReturn("obrisan@example.com");
        when(oidcUser.getSubject()).thenReturn("google-sub-new");
        when(oidcUser.getFullName()).thenReturn("Novi korisnik");
        when(oidcUser.getPicture()).thenReturn(null);

        // Stari račun više se ne može pronaći po Google sub-u
        // jer je pri brisanju googleSub postavljen na null.
        when(userRepository.findByGoogleSub("google-sub-new"))
                .thenReturn(Optional.empty());

        // Stari račun više se ne može pronaći po e-mailu
        // jer je pri brisanju email postavljen na null.
        when(userRepository.findByEmailIgnoreCase("obrisan@example.com"))
                .thenReturn(Optional.empty());

        User savedUser = mock(User.class);
        UUID newUserId = UUID.randomUUID();

        when(savedUser.getId()).thenReturn(newUserId);
        when(savedUser.getStatus()).thenReturn(UserStatus.ONBOARDING);
        when(savedUser.getRole()).thenReturn(null);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        ArtConnectPrincipal result = oidcUserService.processOidcUser(oidcUser);

        assertNotNull(result);
        assertEquals(newUserId, result.getUserId());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());

        User newUser = captor.getValue();

        assertEquals("google-sub-new", newUser.getGoogleSub());
        assertEquals("obrisan@example.com", newUser.getEmail());
        assertEquals(UserStatus.ONBOARDING, newUser.getStatus());
        assertEquals(null, newUser.getRole());
        assertEquals(null, newUser.getOrganizerApproval());
    }

}
