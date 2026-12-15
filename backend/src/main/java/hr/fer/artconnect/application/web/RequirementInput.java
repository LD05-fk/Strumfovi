package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.RequirementType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record RequirementInput(
        UUID id,
        @NotBlank(message = "Naziv zahtjeva ne smije biti prazan.")
        @Size(max = 200, message = "Naziv zahtjeva smije imati najviše 200 znakova.")
        String label,
        @NotNull(message = "Vrsta zahtjeva je obavezna.")
        RequirementType type,
        @NotNull(message = "Broj stavki je obavezan.")
        @Min(value = 1, message = "Broj stavki mora biti najmanje 1.")
        @Max(value = 10, message = "Broj stavki smije biti najviše 10.")
        Integer maxCount,
        @NotNull(message = "Obaveznost zahtjeva je obavezna.")
        Boolean required
) {
    public RequirementInput {
        label = label == null ? null : label.strip();
    }
}
