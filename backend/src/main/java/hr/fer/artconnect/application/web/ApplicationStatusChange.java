package hr.fer.artconnect.application.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApplicationStatusChange(
        @NotNull(message = "Status je obavezan.")
        ApplicationDecisionStatus status,
        @Size(max = 2000, message = "Poruka smije imati najviše 2000 znakova.")
        String message
) {
}
