package hr.fer.artconnect.auth.web;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import hr.fer.artconnect.auth.SessionAuthenticationUpdater;
import hr.fer.artconnect.auth.service.DevLoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import hr.fer.artconnect.common.ApiPaths;
import jakarta.validation.Valid;

@RestController
@RequestMapping(ApiPaths.V1 + "/dev")
@Profile("dev & !prod")
public class DevAuthController {
    private final DevLoginService devLoginService;
    private final SessionAuthenticationUpdater sessionAuthenticationUpdater;
    private final JdbcTemplate jdbc;

    public DevAuthController(
            DevLoginService devLoginService,
            SessionAuthenticationUpdater sessionAuthenticationUpdater,
            JdbcTemplate jdbc) {
        this.devLoginService = devLoginService;
        this.sessionAuthenticationUpdater = sessionAuthenticationUpdater;
        this.jdbc = jdbc;
    }

    @PostMapping("/login-as")
    public CurrentUserDto loginAs(
            @Valid @RequestBody DevLoginRequest loginRequest,
            HttpServletRequest request,
            HttpServletResponse response) {
        var user = devLoginService.loginAs(loginRequest.email());

        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        sessionAuthenticationUpdater.update(user.getId(), request, response);

        return CurrentUserDto.from(user);
    }

    @PostMapping("/reset-user")
    public CurrentUserDto resetUser() {
        return CurrentUserDto.from(devLoginService.resetOnboardingUser());
    }

    @Transactional
    @PostMapping("/reset-statistics-fixture")
    public Map<String, Integer> resetStatisticsFixture() {
        int deletedApplications = jdbc.update("""
                DELETE FROM applications
                WHERE opportunity_id IN (
                    SELECT o.id
                    FROM opportunities o
                    JOIN users u ON u.id = o.organizer_id
                    WHERE u.email IN (
                        'organizator@artconnect.test',
                        'organizator2@artconnect.test'
                    )
                    AND o.title LIKE 'E2E statistika %'
                )
                """);

        int deletedOpportunities = jdbc.update("""
                DELETE FROM opportunities o
                WHERE o.organizer_id IN (
                    SELECT id
                    FROM users
                    WHERE email IN (
                        'organizator@artconnect.test',
                        'organizator2@artconnect.test'
                    )
                )
                AND o.title LIKE 'E2E statistika %'
                """);

        return Map.of(
                "deletedApplications", deletedApplications,
                "deletedOpportunities", deletedOpportunities);
    }
}
