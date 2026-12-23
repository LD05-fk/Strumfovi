package hr.fer.artconnect.report.service;

import static hr.fer.artconnect.common.TimeConfiguration.APP_ZONE;

import hr.fer.artconnect.common.PageRequestParams;
import hr.fer.artconnect.common.PageResponse;
import hr.fer.artconnect.report.domain.MonthlyReport;
import hr.fer.artconnect.report.domain.MonthlyReportRepository;
import hr.fer.artconnect.report.web.MonthlyReportResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MonthlyReportService {
    private final MonthlyReportRepository reports;
    private final Clock clock;

    public MonthlyReportService(MonthlyReportRepository reports, @Qualifier("zagrebClock") Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    @Transactional
    public MonthlyReport generate(YearMonth month) {
        // Početak je uključen, kraj isključen. Svaku ponoć pretvaramo zasebno zbog promjene sata.
        LocalDate periodMonth = month.atDay(1);
        Instant start = periodMonth.atStartOfDay(APP_ZONE).toInstant();
        Instant end = periodMonth.plusMonths(1).atStartOfDay(APP_ZONE).toInstant();

        reports.upsertAutomaticReport(UUID.randomUUID(), periodMonth, start, end, clock.instant());
        // Vraćamo spremljeni red s njegovim stvarnim ID-jem i brojkama za zapis u log.
        return reports.findByPeriodMonth(periodMonth).orElseThrow();
    }

    @Transactional(readOnly = true)
    public PageResponse<MonthlyReportResponse> getReports(PageRequestParams params) {
        // GET čita spremljene izvještaje, a baza primjenjuje redoslijed i straničenje.
        var page = reports.findAll(params.toPageable(Sort.by(Sort.Direction.DESC, "periodMonth")));
        return PageResponse.from(page.map(MonthlyReportResponse::from));
    }
}
