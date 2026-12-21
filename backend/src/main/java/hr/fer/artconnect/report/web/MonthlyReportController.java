package hr.fer.artconnect.report.web;

import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.common.PageRequestParams;
import hr.fer.artconnect.common.PageResponse;
import hr.fer.artconnect.report.service.MonthlyReportService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.V1 + "/admin/reports")
public class MonthlyReportController {
    private final MonthlyReportService reports;

    public MonthlyReportController(MonthlyReportService reports) {
        this.reports = reports;
    }

    // Zajednička pravila provjeravaju broj stranice i veličinu prije dohvata iz baze.
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<MonthlyReportResponse> getReports(@Valid @ModelAttribute PageRequestParams params) {
        return reports.getReports(params);
    }
}
