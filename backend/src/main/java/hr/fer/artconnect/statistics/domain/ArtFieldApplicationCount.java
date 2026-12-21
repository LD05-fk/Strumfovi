package hr.fer.artconnect.statistics.domain;

import java.util.UUID;

public interface ArtFieldApplicationCount {
    UUID getArtFieldId();

    String getCode();

    String getName();

    Long getApplicationCount();
}
