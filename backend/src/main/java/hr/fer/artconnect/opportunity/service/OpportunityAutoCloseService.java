package hr.fer.artconnect.opportunity.service;

import hr.fer.artconnect.opportunity.domain.OpportunityRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Automatsko zatvaranje otvorenih prilika kojima je istekao rok prijave (OPP-04). */
@Service
public class OpportunityAutoCloseService {
    private static final Logger log = LoggerFactory.getLogger(OpportunityAutoCloseService.class);

    private final OpportunityRepository opportunities;
    private final Clock clock;

    public OpportunityAutoCloseService(OpportunityRepository opportunities, @Qualifier("geocodingClock") Clock clock) {
        this.opportunities = opportunities;
        // Isti UTC Clock kao OpportunityService
        this.clock = clock;
    }

    /**
     * Prebacuje prilike iz {@code OPEN} u {@code CLOSED} kad je rok jednak sadašnjem trenutku ili raniji,
     * kao i ručna promjena statusa (rok jednak trenutku već je istekao). Ostali statusi se ne diraju.
     *
     * @return broj zatvorenih prilika
     */
    @Transactional
    public int closeExpired() {
        int closed = opportunities.closeExpired(OffsetDateTime.now(clock));
        if (closed > 0) {
            log.info("Automatski zatvoreno {} prilika", closed);
        }
        return closed;
    }
}
