package hr.fer.artconnect.statistics.web;

import hr.fer.artconnect.opportunity.web.CatalogRef;

public record ApplicationsByArtField(CatalogRef artField, long count) {}
