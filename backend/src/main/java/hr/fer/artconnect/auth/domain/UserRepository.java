package hr.fer.artconnect.auth.domain;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByGoogleSub(String googleSub);

    Optional<User> findByEmailIgnoreCase(String email);

    long countByRoleAndStatus(UserRole role, UserStatus status);

    // Zaključavanje reda usklađuje promjenu blokade i izmjene organizatorovih prilika.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u FROM User u
            WHERE u.role = hr.fer.artconnect.auth.domain.UserRole.ADMIN
              AND u.status = hr.fer.artconnect.auth.domain.UserStatus.ACTIVE
            ORDER BY u.id
            """)
    List<User> findActiveAdministratorsForUpdate();

    // Uvjet u bazi osigurava da i dva istodobna zahtjeva mogu odabrati ulogu samo jednom.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE User u SET u.role = :role, u.status = hr.fer.artconnect.auth.domain.UserStatus.ACTIVE,
                u.organizerApproval = :approval, u.updatedAt = :updatedAt
            WHERE u.id = :id AND u.status = hr.fer.artconnect.auth.domain.UserStatus.ONBOARDING
            """)
    int chooseRole(UUID id, UserRole role, OrganizerApproval approval, OffsetDateTime updatedAt);
}
