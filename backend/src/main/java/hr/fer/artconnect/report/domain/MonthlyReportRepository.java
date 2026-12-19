package hr.fer.artconnect.report.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Osnovno spremanje i dohvat mjesečnih izvještaja. */
public interface MonthlyReportRepository extends JpaRepository<MonthlyReport, UUID> {
}
