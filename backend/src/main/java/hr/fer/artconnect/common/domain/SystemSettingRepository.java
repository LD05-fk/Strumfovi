package hr.fer.artconnect.common.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, String> {
    @Modifying
    @Query(value = """
            INSERT INTO system_settings (key, value, updated_at, updated_by)
            VALUES (:key, :value, CURRENT_TIMESTAMP, :updatedBy)
            ON CONFLICT (key) DO UPDATE
            SET value = EXCLUDED.value, updated_at = EXCLUDED.updated_at, updated_by = EXCLUDED.updated_by
            """, nativeQuery = true)
    void upsert(@Param("key") String key, @Param("value") String value, @Param("updatedBy") UUID updatedBy);
}
