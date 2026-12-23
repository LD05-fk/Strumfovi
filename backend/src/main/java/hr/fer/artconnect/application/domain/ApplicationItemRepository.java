package hr.fer.artconnect.application.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationItemRepository extends JpaRepository<ApplicationItem, UUID> {
    List<ApplicationItem> findAllByApplication_IdOrderByPositionAsc(UUID applicationId);

    @EntityGraph(attributePaths = "application")
    List<ApplicationItem> findAllByApplication_IdIn(Collection<UUID> applicationIds);

    /** Stavke za detalj prijave, poretkom zahtjeva pa {@code position}, s prilozima u istom upitu. */
    @Query("""
            SELECT item FROM ApplicationItem item
            JOIN FETCH item.requirement requirement
            LEFT JOIN FETCH item.file
            LEFT JOIN FETCH item.artwork
            WHERE item.application.id = :applicationId
            ORDER BY requirement.position, item.position
            """)
    List<ApplicationItem> findAllForDetail(@Param("applicationId") UUID applicationId);

    /** Brisanje odmah, prije umetanja novih stavki pri dopuni. */
    @Modifying
    @Query("DELETE FROM ApplicationItem item WHERE item.application.id = :applicationId")
    void deleteAllByApplicationId(@Param("applicationId") UUID applicationId);

    /** Odgovori na zahtjeve čija se vrsta promijenila više ne pripadaju novoj vrsti. */
    @Modifying
    @Query("DELETE FROM ApplicationItem item WHERE item.requirement.id IN :requirementIds")
    void deleteAllByRequirementIdIn(@Param("requirementIds") Collection<UUID> requirementIds);

    boolean existsByFile_Id(UUID fileId);

    boolean existsByFile_IdAndApplication_Opportunity_Organizer_Id(UUID fileId, UUID organizerId);

    boolean existsByArtwork_IdAndApplication_Opportunity_Organizer_Id(UUID artworkId, UUID organizerId);

    List<ApplicationItem> findAllByFile_IdIn(Collection<UUID> fileIds);
}
