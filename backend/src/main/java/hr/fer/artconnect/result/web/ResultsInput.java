package hr.fer.artconnect.result.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record ResultsInput(
        @NotBlank @Size(max = 10000) String announcement,
        @NotNull @Size(max = 500) List<@NotNull @Valid ParticipantInput> participants
) {
    public record ParticipantInput(@NotNull UUID artistId, @Min(1) @Max(3) Integer rank) {}
}
