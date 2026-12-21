package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

class ApplicationTransitionTest {

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"SUBMITTED", "UNDER_REVIEW", "NEEDS_INFO"})
    void povlacenjeDopustenoPrijeOdluke(ApplicationStatus status) {
        Application application = application(status);
        application.withdraw();
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(application.getStatusMessage()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"ACCEPTED", "REJECTED", "WITHDRAWN"})
    void povlacenjeIzZavrsnogStanjaVraca409(ApplicationStatus status) {
        Application application = application(status);
        assertThatThrownBy(application::withdraw).isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        assertThat(application.getStatus()).isEqualTo(status);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = "NEEDS_INFO", mode = EnumSource.Mode.EXCLUDE)
    void dopunaSamoIzNeedsInfo(ApplicationStatus status) {
        Application application = application(status);
        assertThatThrownBy(application::resubmit).isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        assertThat(application.getStatus()).isEqualTo(status);
    }

    @org.junit.jupiter.api.Test
    void dopunaIzNeedsInfoVracaSubmitted() {
        Application application = application(ApplicationStatus.NEEDS_INFO);
        ReflectionTestUtils.setField(application, "statusMessage", "Dopunite.");
        application.resubmit();
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(application.getStatusMessage()).isNull();
        assertThat(application.getSubmittedAt()).isNotNull();
    }

    private static Application application(ApplicationStatus status) {
        Application application = Application.create(null, null);
        ReflectionTestUtils.setField(application, "status", status);
        return application;
    }
}
