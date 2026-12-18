package hr.fer.artconnect.file.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty(name = "artconnect.jobs.enabled", matchIfMissing = true)
public class UnlinkedAttachmentCleanupJob {
    private static final Logger log =
            LoggerFactory.getLogger(UnlinkedAttachmentCleanupJob.class);

    private final UnlinkedAttachmentCleanupService cleanup;

    public UnlinkedAttachmentCleanupJob(UnlinkedAttachmentCleanupService cleanup) {
        this.cleanup = cleanup;
    }

    @Scheduled(fixedDelayString = "PT1H")
    public void run() {
        int deleted = cleanup.cleanup();
        log.info("Obrisano {} nevezanih priloga prijave.", deleted);
    }
}
