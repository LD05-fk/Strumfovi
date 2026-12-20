package hr.fer.artconnect.application.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Tijelo predaje prijave; stavke prema zahtjevima prilike provjerava ApplicationItemsValidator. */
public record ApplicationInput(
        @NotNull(message = "Popis stavki je obavezan.")
        @Size(max = 100, message = "Prijava smije imati najviše 100 stavki.")
        List<@NotNull(message = "Stavka ne smije biti prazna.") ApplicationItemInput> items
) {
}
