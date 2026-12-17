package hr.fer.artconnect.application.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, UUID> {
    /** Aktivna je svaka prijava koja nije povučena - pravilo indeksa ux_app_active (ALREADY_APPLIED). */
    Optional<Application> findByOpportunity_IdAndArtist_IdAndStatusNot(
            UUID opportunityId, UUID artistId, ApplicationStatus status);

    Page<Application> findAllByArtist_Id(UUID artistId, Pageable pageable);

    Page<Application> findAllByOpportunity_Id(UUID opportunityId, Pageable pageable);

    long countByOpportunity_IdAndStatus(UUID opportunityId, ApplicationStatus status);

    boolean existsByOpportunity_Id(UUID opportunityId);

    /** Ima li umjetnik ijednu prijavu na priliku, u bilo kojem statusu (i WITHDRAWN). */
    boolean existsByOpportunity_IdAndArtist_Id(UUID opportunityId, UUID artistId);
}
