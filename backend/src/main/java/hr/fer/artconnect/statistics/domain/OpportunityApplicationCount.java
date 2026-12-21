package hr.fer.artconnect.statistics.domain;

import java.util.UUID;

public interface OpportunityApplicationCount {
    UUID getOpportunityId();

    String getTitle();

    Long getApplicationCount();
}
