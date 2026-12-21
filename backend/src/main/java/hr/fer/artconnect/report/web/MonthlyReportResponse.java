package hr.fer.artconnect.report.web;

import hr.fer.artconnect.report.domain.MonthlyReport;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

public record MonthlyReportResponse(UUID id, String periodMonth, int newArtists, int totalArtists,
        int newOpportunities, int totalOpportunities, int newApplications, int totalApplications,
        Instant generatedAt, boolean automatic) {

    public static MonthlyReportResponse from(MonthlyReport report) {
        // U bazi je mjesec zapisan prvim danom, a API šalje godinu i mjesec te oznaku automatske izrade.
        return new MonthlyReportResponse(report.getId(), YearMonth.from(report.getPeriodMonth()).toString(),
                report.getNewArtists(), report.getTotalArtists(), report.getNewOpportunities(),
                report.getTotalOpportunities(), report.getNewApplications(), report.getTotalApplications(),
                report.getGeneratedAt(), report.getGeneratedBy() == null);
    }
}
