package hr.fer.artconnect.opportunity.service;

import java.util.Optional;
import java.util.UUID;

/**
 * Prijave umjetnika na priliku. Implementira je modul prijava, pa modul prilika ne ovisi o njemu.
 */
public interface OpportunityApplicantLookup {
    /** @return true ako postoji prijava umjetnika na priliku u bilo kojem statusu, uključujući povučenu */
    boolean hasApplied(UUID opportunityId, UUID artistId);

    /** @return ID umjetnikove prijave na priliku u statusu različitom od WITHDRAWN */
    Optional<UUID> findActiveApplicationId(UUID opportunityId, UUID artistId);
}
