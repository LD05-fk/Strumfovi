package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.service.RequirementComplianceEvaluator;
import hr.fer.artconnect.application.service.RequirementComplianceEvaluator.UnsatisfiedRequirement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class RequirementComplianceEvaluatorTest {
    private final RequirementComplianceEvaluator evaluator = new RequirementComplianceEvaluator();

    @Test
    void zadovoljenaPrijavaNemaNezadovoljenihZahtjeva() {
        var letter = requirement("Motivacijsko pismo", 1, true);
        var optional = requirement("Poveznica", 1, false);

        assertThat(evaluator.evaluate(List.of(text(letter)), List.of(letter, optional))).isEmpty();
    }

    @Test
    void vraćaObavezanBezStavkeIZahtjevSPrevišeStavki() {
        var letter = requirement("Motivacijsko pismo", 1, true);
        var images = requirement("Portfolio slike", 2, false);
        var emptyItem = ApplicationItem.ofText(null, letter, null, (short) 0);

        var unsatisfied = evaluator.evaluate(List.of(emptyItem, text(images), text(images), text(images)),
                List.of(letter, images));

        assertThat(unsatisfied).containsExactly(
                new UnsatisfiedRequirement(letter, 0), new UnsatisfiedRequirement(images, 3));
    }

    @Test
    void porukaNabrajaNezadovoljeneZahtjeve() {
        var letter = requirement("Motivacijsko pismo", 1, true);
        var images = requirement("Portfolio slike", 4, false);

        assertThat(evaluator.generateMessage(List.of(
                new UnsatisfiedRequirement(letter, 0), new UnsatisfiedRequirement(images, 6))))
                .isEqualTo("Organizator je izmijenio zahtjeve prijave. Dopunite prijavu: "
                        + "„Motivacijsko pismo” – nedostaje (priložite 1 do 1); "
                        + "„Portfolio slike” – priloženo 6, dopušteno najviše 4.");
        assertThat(evaluator.generateMessage(List.of())).isNull();
    }

    @Test
    void dugaPorukaSeSkraćujeNa2000Znakova() {
        List<UnsatisfiedRequirement> unsatisfied = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            unsatisfied.add(new UnsatisfiedRequirement(requirement("Z".repeat(190) + i, 1, true), 0));
        }

        String message = evaluator.generateMessage(unsatisfied);

        assertThat(message).hasSizeLessThanOrEqualTo(2000).matches("(?s).*; … i još \\d+ stavki\\.$");
        int shown = message.split("„").length - 1;
        assertThat(message).endsWith("i još " + (30 - shown) + " stavki.");
    }

    private static ApplicationRequirement requirement(String label, int maxCount, boolean required) {
        var requirement = ApplicationRequirement.create(null, label, RequirementType.TEXT, (short) maxCount,
                required, (short) 0);
        ReflectionTestUtils.setField(requirement, "id", UUID.randomUUID());
        return requirement;
    }

    private static ApplicationItem text(ApplicationRequirement requirement) {
        return ApplicationItem.ofText(null, requirement, "tekst", (short) 0);
    }
}
