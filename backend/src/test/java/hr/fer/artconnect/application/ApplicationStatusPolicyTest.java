package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.service.ApplicationStatusPolicy;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.application.web.ApplicationDecisionStatus;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ApplicationStatusPolicyTest {
    private final ApplicationStatusPolicy policy = new ApplicationStatusPolicy();

    @ParameterizedTest
    @MethodSource("transitions")
    void provjeravaSvihDvadesetCetiriPrijelaza(
            ApplicationStatus from, ApplicationDecisionStatus target) {
        ApplicationStatus to = target.toApplicationStatus();
        boolean allowed = switch (from) {
            case SUBMITTED -> true;
            case UNDER_REVIEW -> target != ApplicationDecisionStatus.UNDER_REVIEW;
            case NEEDS_INFO -> target == ApplicationDecisionStatus.REJECTED;
            case ACCEPTED, REJECTED, WITHDRAWN -> false;
        };

        assertThat(policy.allows(from, to)).isEqualTo(allowed);
        if (allowed) {
            policy.validate(from, to);
        } else {
            assertThatThrownBy(() -> policy.validate(from, to))
                    .isInstanceOfSatisfying(ApiException.class,
                            error -> assertThat(error.getCode()).isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
        }
    }

    private static Stream<Arguments> transitions() {
        return Stream.of(ApplicationStatus.values())
                .flatMap(from -> Stream.of(ApplicationDecisionStatus.values())
                        .map(target -> Arguments.of(from, target)));
    }
}
