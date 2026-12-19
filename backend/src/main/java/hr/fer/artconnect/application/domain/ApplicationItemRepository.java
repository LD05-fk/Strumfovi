package hr.fer.artconnect.application.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationItemRepository extends JpaRepository<ApplicationItem, UUID> {
    List<ApplicationItem> findAllByApplication_IdOrderByPositionAsc(UUID applicationId);

    boolean existsByFile_Id(UUID fileId);

    List<ApplicationItem> findAllByFile_IdIn(Collection<UUID> fileIds);
}
