package hr.fer.artconnect.admin.web;

import hr.fer.artconnect.admin.service.AdminUserService;
import hr.fer.artconnect.admin.service.UserRoleChangeService;
import hr.fer.artconnect.admin.service.UserBlockService;
import hr.fer.artconnect.auth.ArtConnectPrincipal;
import hr.fer.artconnect.common.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final AdminUserService users;
    private final UserBlockService userBlocks;
    private final UserRoleChangeService roleChanges;

    public AdminUserController(AdminUserService users, UserBlockService userBlocks,
            UserRoleChangeService roleChanges) {
        this.users = users;
        this.userBlocks = userBlocks;
        this.roleChanges = roleChanges;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AdminUser> getUsers(@Valid @ModelAttribute AdminUserQueryParams params) {
        return users.getUsers(params);
    }

    @PostMapping("/{userId}/block")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUser blockUser(@PathVariable UUID userId, @AuthenticationPrincipal ArtConnectPrincipal admin) {
        // ID administratora dolazi iz njegove prijave, a ID računa iz putanje zahtjeva.
        return userBlocks.block(userId, admin.getUserId());
    }

    @PostMapping("/{userId}/unblock")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUser unblockUser(@PathVariable UUID userId) {
        return userBlocks.unblock(userId);
    }

    @PostMapping("/{userId}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUser changeRole(@PathVariable UUID userId, @Valid @RequestBody RoleChange roleChange) {
        return roleChanges.changeRole(userId, roleChange.role());
    }
}
