package hr.fer.artconnect.application.web;

import java.util.UUID;

/** Jedna stavka prijave iz tijela predaje ili dopune; pravila provjerava ApplicationItemsValidator. */
public record ApplicationItemInput(
        UUID requirementId,
        String textValue,
        String urlValue,
        UUID fileId,
        UUID artworkId
) {
    public ApplicationItemInput {
        textValue = textValue == null ? null : textValue.strip();
    }
}
