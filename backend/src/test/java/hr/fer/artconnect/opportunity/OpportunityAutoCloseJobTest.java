package hr.fer.artconnect.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.common.SchedulingConfiguration;
import hr.fer.artconnect.opportunity.service.OpportunityAutoCloseJob;
import hr.fer.artconnect.opportunity.service.OpportunityAutoCloseService;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;

@ExtendWith(OutputCaptureExtension.class)
class OpportunityAutoCloseJobTest {
    private static final String ENABLED = "artconnect.jobs.opportunity-auto-close.enabled";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(SchedulingConfiguration.class, OpportunityAutoCloseJob.class)
            .withBean(OpportunityAutoCloseService.class, () -> mock(OpportunityAutoCloseService.class));

    @Test
    void greskaJednogPokretanjaSeZapisujeKaoErrorISljedecePokretanjeRadi(CapturedOutput output) {
        OpportunityAutoCloseService service = mock(OpportunityAutoCloseService.class);
        when(service.closeExpired())
                .thenThrow(new DataAccessResourceFailureException("Baza nije dostupna"))
                .thenReturn(1);
        OpportunityAutoCloseJob job = new OpportunityAutoCloseJob(service);

        // Iznimka ne smije izaći iz posla, inače bi je raspored tretirao kao neuspjeh zadatka.
        assertThatCode(job::run).doesNotThrowAnyException();
        assertThat(output).contains("ERROR").contains("Automatsko zatvaranje prilika nije uspjelo")
                .contains("Baza nije dostupna");

        job.run();
        verify(service, times(2)).closeExpired();
    }

    @Test
    void zadanoSePosaoPokreceSvakeMinute() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(OpportunityAutoCloseJob.class);
            assertThat(context.getBean(ScheduledTaskHolder.class).getScheduledTasks()).singleElement()
                    .satisfies(task -> {
                        assertThat(task.toString()).contains("OpportunityAutoCloseJob.run");
                        assertThat(task.getTask()).isInstanceOfSatisfying(FixedDelayTask.class,
                                fixedDelay -> assertThat(fixedDelay.getIntervalDuration())
                                        .isEqualTo(Duration.ofMinutes(1)));
                    });
        });
    }

    @Test
    void postavkaFalseIskljucujeAutomatskoPokretanje() {
        contextRunner.withPropertyValues(ENABLED + "=false").run(context -> {
            assertThat(context).doesNotHaveBean(OpportunityAutoCloseJob.class);
            assertThat(context.getBean(ScheduledTaskHolder.class).getScheduledTasks()).isEmpty();
        });
    }
}
