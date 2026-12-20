package hr.fer.artconnect.application.web;

import hr.fer.artconnect.artwork.web.ArtworkDto;
import hr.fer.artconnect.file.service.StoredFileDto;
import java.util.UUID;

/** Shema ApplicationItem; {@code file} i {@code artwork} su null kad je prilog obrisan. */
public record ApplicationItemDto(
        UUID id,
        UUID requirementId,
        String textValue,
        String urlValue,
        StoredFileDto file,
        ArtworkDto artwork
) {
}
