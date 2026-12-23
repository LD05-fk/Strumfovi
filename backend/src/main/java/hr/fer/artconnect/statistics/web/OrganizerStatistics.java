package hr.fer.artconnect.statistics.web;

import java.util.List;

public record OrganizerStatistics(
        List<ApplicationsByArtField> applicationsByArtField,
        long acceptedArtists,
        List<ApplicationsByOpportunity> applicationsByOpportunity
) {}
