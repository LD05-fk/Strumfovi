package hr.fer.artconnect.opportunity.service;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Svake minute pokreće {@link OpportunityAutoCloseService#closeExpired()}. Prvo pokretanje je odmah nakon
 * starta aplikacije, pa se nakon paljenja poslužitelja zatvore i prilike kojima je rok istekao dok je bio
 * ugašen. S {@code artconnect.jobs.opportunity-auto-close.enabled=false} bean ne postoji i posao se ne
 * pokreće sam; testovi tada {@code closeExpired()} pozivaju izravno.
 */
@Component
@ConditionalOnBooleanProperty(name = "artconnect.jobs.opportunity-auto-close.enabled", matchIfMissing = true)
public class OpportunityAutoCloseJob {
    private static final Logger log = LoggerFactory.getLogger(OpportunityAutoCloseJob.class);

    private final OpportunityAutoCloseService autoClose;

    public OpportunityAutoCloseJob(OpportunityAutoCloseService autoClose) {
        this.autoClose = autoClose;
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void run() {
        try {
            autoClose.closeExpired();
        } catch (RuntimeException exception) {
            // Greška se samo zapisuje: raspored ostaje aktivan i sljedeće pokretanje je za minutu.
            log.error("Automatsko zatvaranje prilika nije uspjelo, sljedeći pokušaj za minutu", exception);
        }
    }
}
