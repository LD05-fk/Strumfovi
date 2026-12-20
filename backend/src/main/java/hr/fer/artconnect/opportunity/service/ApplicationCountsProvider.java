package hr.fer.artconnect.opportunity.service;

import hr.fer.artconnect.opportunity.web.ApplicationCounts;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Brojevi prijava po statusu. Implementira ga modul prijava, pa modul prilika ne ovisi o njemu. */
@FunctionalInterface
public interface ApplicationCountsProvider {
    /** Vraća brojeve za sve tražene prilike jednim upitom; prilika bez prijava ima nule. */
    Map<UUID, ApplicationCounts> getCounts(Collection<UUID> opportunityIds);
}
