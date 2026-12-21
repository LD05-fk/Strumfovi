package hr.fer.artconnect.catalog.web;

import hr.fer.artconnect.auth.ArtConnectPrincipal;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.common.ApiPaths;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.V1 + "/admin/settings")
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingsController {
    private final SettingsService settings;

    public AdminSettingsController(SettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    public UploadLimits getSettings() {
        return settings.getUploadLimits();
    }

    @PutMapping
    public UploadLimits updateSettings(
            @Valid @RequestBody UploadLimits limits,
            @AuthenticationPrincipal ArtConnectPrincipal admin) {
        return settings.updateUploadLimits(limits, admin.getUserId());
    }
}
