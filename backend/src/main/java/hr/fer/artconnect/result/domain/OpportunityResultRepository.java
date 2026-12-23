package hr.fer.artconnect.result.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;


public interface OpportunityResultRepository extends JpaRepository<OpportunityResult, UUID> {
}
