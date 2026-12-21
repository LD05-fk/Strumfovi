package hr.fer.artconnect.report.service;

import static hr.fer.artconnect.common.TimeConfiguration.APP_ZONE;

import hr.fer.artconnect.report.domain.MonthlyReport;
import java.time.Clock;
import java.time.YearMonth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonthlyReportJob {
    private static final Logger log = LoggerFactory.getLogger(MonthlyReportJob.class);

    private final MonthlyReportService reports;
    private final Clock clock;

    public MonthlyReportJob(MonthlyReportService reports, @Qualifier("zagrebClock") Clock clock) {
        this.reports = reports;
        this.clock = clock;
    }

    // Prvi dan u mjesecu u 01:00. U testovima se raspored može isključiti vrijednošću "-".
    @Scheduled(cron = "${artconnect.jobs.monthly-report.cron:0 0 1 1 * *}", zone = "Europe/Zagreb")
    public void generatePreviousMonth() {
        YearMonth month = previousMonth();
        try {
            MonthlyReport report = reports.generate(month);
            log.info("Mjesečni izvještaj za {}. Umjetnici (novi/ukupno): {}/{}. Prilike: {}/{}. Prijave: {}/{}.",
                    month, report.getNewArtists(), report.getTotalArtists(), report.getNewOpportunities(),
                    report.getTotalOpportunities(), report.getNewApplications(), report.getTotalApplications());
        } catch (RuntimeException exception) {
            // Servis poništava neuspjeli upis, a posao bilježi grešku i ostaje na rasporedu.
            log.error("Generiranje mjesečnog izvještaja za {} nije uspjelo", month, exception);
        }
    }

    YearMonth previousMonth() {
        // Isti trenutak može biti u drugom mjesecu u UTC-u i u Zagrebu.
        return YearMonth.from(clock.instant().atZone(APP_ZONE)).minusMonths(1);
    }
}
