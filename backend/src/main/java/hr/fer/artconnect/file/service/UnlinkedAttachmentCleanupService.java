package hr.fer.artconnect.file.service;

import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UnlinkedAttachmentCleanupService {
    private final StoredFileRepository storedFiles;
    private final FileStorageService storage;
    private final Clock clock;

    public UnlinkedAttachmentCleanupService(StoredFileRepository storedFiles,
            FileStorageService storage, @Qualifier("zagrebClock") Clock clock) {
        this.storedFiles = storedFiles;
        this.storage = storage;
        this.clock = clock;
    }

    @Transactional
    public int cleanup() {
        OffsetDateTime cutoff = OffsetDateTime.now(clock).minusHours(24);
        List<StoredFile> candidates =
                storedFiles.findUnlinkedAttachmentsOlderThan(cutoff);
        int deleted = 0;
        for (StoredFile candidate : candidates) {
            deleted += storage.deleteNow(candidate);
        }
        return deleted;
    }
}
