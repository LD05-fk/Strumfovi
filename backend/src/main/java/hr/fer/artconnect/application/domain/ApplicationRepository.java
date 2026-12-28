package hr.fer.artconnect.application.domain;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {
    /** Aktivna je svaka prijava koja nije povučena - pravilo indeksa ux_app_active (ALREADY_APPLIED). */
    Optional<Application> findByOpportunity_IdAndArtist_IdAndStatusNot(
            UUID opportunityId, UUID artistId, ApplicationStatus status);

    /** Popis prijava umjetnika; prilika i umjetnik dolaze istim upitom. */
    @EntityGraph(attributePaths = {"opportunity", "artist"})
    Page<Application> findAllByArtist_Id(UUID artistId, Pageable pageable);

    @EntityGraph(attributePaths = {"opportunity", "artist"})
    Page<Application> findAllByArtist_IdAndStatusIn(UUID artistId, Collection<ApplicationStatus> statuses,
            Pageable pageable);

    /** Prijava za detalj, s prilikom i umjetnikom. */
    @Query("""
            SELECT application FROM Application application
            JOIN FETCH application.opportunity JOIN FETCH application.artist
            WHERE application.id = :id
            """)
    Optional<Application> findDetailById(@Param("id") UUID id);

    /** Prilika prijave, bez učitavanja prijave, da se prilika zaključa prije prijave. */
    @Query("SELECT application.opportunity.id FROM Application application WHERE application.id = :id")
    Optional<UUID> findOpportunityId(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT application FROM Application application WHERE application.id = :id")
    Optional<Application> findByIdForUpdate(@Param("id") UUID id);

    /** Zaključava neodlučene prijave dok se ne provjeri usklađenost s izmijenjenim zahtjevima. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT application FROM Application application
            WHERE application.opportunity.id = :opportunityId AND application.status IN :statuses
            """)
    List<Application> findAllByOpportunity_IdAndStatusInForUpdate(
            @Param("opportunityId") UUID opportunityId, @Param("statuses") Collection<ApplicationStatus> statuses);

    Page<Application> findAllByOpportunity_Id(UUID opportunityId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT application FROM Application application
            WHERE application.artist.id = :artistId AND application.status IN :statuses
            ORDER BY application.id
            """)
    List<Application> findByArtistIdAndStatusInForUpdate(@Param("artistId") UUID artistId,
            @Param("statuses") Collection<ApplicationStatus> statuses);

    @EntityGraph(attributePaths = {"opportunity", "artist"})
    Page<Application> findAllByOpportunity_IdAndStatusNot(
            UUID opportunityId, ApplicationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"opportunity", "artist"})
    Page<Application> findAllByOpportunity_IdAndStatusIn(
            UUID opportunityId, Collection<ApplicationStatus> statuses, Pageable pageable);

    long countByOpportunity_IdAndStatus(UUID opportunityId, ApplicationStatus status);

    /** Pri objavi rezultata potvrđuje prihvaćene prijave za cijeli popis umjetnika jednim upitom. */
    @Query("""
            SELECT application.artist.id FROM Application application
            WHERE application.opportunity.id = :opportunityId
              AND application.status = hr.fer.artconnect.application.domain.ApplicationStatus.ACCEPTED
              AND application.artist.id IN :artistIds
            """)
    List<UUID> findAcceptedArtistIds(@Param("opportunityId") UUID opportunityId,
            @Param("artistIds") Collection<UUID> artistIds);

    boolean existsByOpportunity_Id(UUID opportunityId);

    /** Ima li umjetnik ijednu prijavu na priliku, u bilo kojem statusu (i WITHDRAWN). */
    boolean existsByOpportunity_IdAndArtist_Id(UUID opportunityId, UUID artistId);

    /** ID aktivne (nepovučene) prijave umjetnika na priliku; zbog ux_app_active najviše jedna. */
    @Query("""
            SELECT application.id FROM Application application
            WHERE application.opportunity.id = :opportunityId AND application.artist.id = :artistId
              AND application.status <> hr.fer.artconnect.application.domain.ApplicationStatus.WITHDRAWN
            """)
    Optional<UUID> findActiveId(@Param("opportunityId") UUID opportunityId, @Param("artistId") UUID artistId);

    /** Broj prijava po prilici i statusu, za cijelu stranicu prilika jednim upitom. */
    @Query("""
            SELECT new hr.fer.artconnect.application.domain.ApplicationStatusCount(
                application.opportunity.id, application.status, COUNT(application))
            FROM Application application
            WHERE application.opportunity.id IN :opportunityIds
            GROUP BY application.opportunity.id, application.status
            """)
    List<ApplicationStatusCount> countByStatus(@Param("opportunityIds") Collection<UUID> opportunityIds);
}
