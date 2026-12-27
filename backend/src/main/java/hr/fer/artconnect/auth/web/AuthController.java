package hr.fer.artconnect.auth.web;

import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.SessionAuthenticationUpdater;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.service.AccountDeletionService;
import hr.fer.artconnect.auth.service.RoleSelectionService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {
    private static final String CONFIRM_DELETE_HEADER = "X-Confirm-Delete";
    private static final String CONFIRM_DELETE_VALUE = "OBRISI";

    private final CurrentUserProvider currentUserProvider;
    private final RoleSelectionService roleSelectionService;
    private final SessionAuthenticationUpdater sessionAuthenticationUpdater;
    private final AccountDeletionService accountDeletionService;

    public AuthController(CurrentUserProvider currentUserProvider, RoleSelectionService roleSelectionService,
            SessionAuthenticationUpdater sessionAuthenticationUpdater,
            AccountDeletionService accountDeletionService) {
        this.currentUserProvider = currentUserProvider;
        this.roleSelectionService = roleSelectionService;
        this.sessionAuthenticationUpdater = sessionAuthenticationUpdater;
        this.accountDeletionService = accountDeletionService;
    }

    @GetMapping("/api/v1/me")
    public CurrentUserDto me() {
        // Provider čita aktualne podatke iz baze, a ne kopiju spremljenu u sesiji.
        return CurrentUserDto.from(currentUserProvider.getCurrentUser());
    }

    @PostMapping("/api/v1/me/role")
    public CurrentUserDto chooseRole(@Valid @RequestBody ChooseRoleRequest body,
            HttpServletRequest request, HttpServletResponse response) {
        var user = roleSelectionService.chooseRole(UserRole.valueOf(body.role()));
        // Servis je već potvrdio transakciju; tek sada spremamo nova prava u sesiju.
        sessionAuthenticationUpdater.update(user.getId(), request, response);
        return CurrentUserDto.from(user);
    }

    @DeleteMapping("/api/v1/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@RequestHeader(name = CONFIRM_DELETE_HEADER, required = false) String confirmation,
            Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        if (!CONFIRM_DELETE_VALUE.equals(confirmation)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Brisanje računa nije potvrđeno.",
                    List.of(new FieldIssue(CONFIRM_DELETE_HEADER, "Vrijednost mora biti OBRISI.")));
        }
        accountDeletionService.deleteCurrentUser();
        // Poništena Spring Session sesija u odgovoru ističe i kolačić SESSION.
        new SecurityContextLogoutHandler().logout(request, response, authentication);
    }
}
