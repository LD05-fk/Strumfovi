package hr.fer.artconnect.application.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RequirementsUpdate(
        @NotNull(message = "Popis zahtjeva je obavezan.")
        @Size(max = 20, message = "Popis smije sadržavati najviše 20 zahtjeva.")
        List<@NotNull(message = "Zahtjev ne smije biti prazan.") @Valid RequirementInput> items
) {
}
