package hr.fer.artconnect.file.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, UUID> {
    List<StoredFile> findAllByOwner_Id(UUID ownerId);

    @Query("""
            select file from StoredFile file
            where file.purpose = hr.fer.artconnect.file.domain.FilePurpose.APPLICATION_ATTACHMENT
              and file.createdAt < :cutoff
              and not exists (
                  select 1 from hr.fer.artconnect.application.domain.ApplicationItem item
                  where item.file.id = file.id
              )
            """)
    List<StoredFile> findUnlinkedAttachmentsOlderThan(@Param("cutoff") OffsetDateTime cutoff);
}
