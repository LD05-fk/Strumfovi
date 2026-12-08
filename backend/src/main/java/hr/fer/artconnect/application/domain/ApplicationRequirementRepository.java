package hr.fer.artconnect.application.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRequirementRepository extends JpaRepository<ApplicationRequirement, UUID> {
    List<ApplicationRequirement> findAllByOpportunity_IdOrderByPositionAsc(UUID opportunityId);
}
