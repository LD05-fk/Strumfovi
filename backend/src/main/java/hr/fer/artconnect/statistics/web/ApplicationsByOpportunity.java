package hr.fer.artconnect.statistics.web;

import java.util.UUID;

public record ApplicationsByOpportunity(UUID opportunityId, String title, long count) {}
