package hr.fer.artconnect.admin.web;

import hr.fer.artconnect.auth.domain.UserRole;
import jakarta.validation.constraints.NotNull;

public record RoleChange(
        @NotNull(message = "Uloga je obavezna.")
        UserRole role) {
}
