package hr.fer.artconnect.application.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationItemRepository extends JpaRepository<ApplicationItem, UUID> {
    List<ApplicationItem> findAllByApplication_IdOrderByPositionAsc(UUID applicationId);

    boolean existsByFile_Id(UUID fileId);

    @Modifying
    @Query("DELETE FROM ApplicationItem item WHERE item.requirement.id = :requirementId")
    void deleteAllByRequirementId(@Param("requirementId") UUID requirementId);
}
