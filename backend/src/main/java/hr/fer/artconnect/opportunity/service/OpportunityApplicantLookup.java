package hr.fer.artconnect.opportunity.service;

import java.util.UUID;

/**
 * Provjera ima li umjetnik prijavu na priliku. Implementira je modul prijava, pa modul prilika
 * ne ovisi o njemu.
 */
@FunctionalInterface
public interface OpportunityApplicantLookup {
    /** @return true ako postoji prijava umjetnika na priliku u bilo kojem statusu, uključujući povučenu */
    boolean hasApplied(UUID opportunityId, UUID artistId);
}
