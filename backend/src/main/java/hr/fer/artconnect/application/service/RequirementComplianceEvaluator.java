package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Ocjenjuje zadovoljava li spremljena prijava trenutne zahtjeve prilike i gradi poruku za umjetnika. */
@Component
public class RequirementComplianceEvaluator {
    static final int MAX_MESSAGE_LENGTH = 2000;
    private static final String PREFIX = "Organizator je izmijenio zahtjeve prijave. Dopunite prijavu: ";

    public record UnsatisfiedRequirement(ApplicationRequirement requirement, int attachedCount) {
    }

    /** Vraća zahtjeve koji su obavezni a nemaju stavku, ili imaju više stavki od maxCount; prazne stavke se ne broje. */
    public List<UnsatisfiedRequirement> evaluate(List<ApplicationItem> applicationItems,
            List<ApplicationRequirement> requirements) {
        Map<UUID, Integer> countByRequirement = new HashMap<>();
        for (ApplicationItem item : applicationItems) {
            if (item.hasValue()) {
                countByRequirement.merge(item.getRequirement().getId(), 1, Integer::sum);
            }
        }

        List<UnsatisfiedRequirement> unsatisfied = new ArrayList<>();
        for (ApplicationRequirement requirement : requirements) {
            int count = countByRequirement.getOrDefault(requirement.getId(), 0);
            if ((requirement.isRequired() && count == 0) || count > requirement.getMaxCount()) {
                unsatisfied.add(new UnsatisfiedRequirement(requirement, count));
            }
        }
        return unsatisfied;
    }

    /** Poruka na hrvatskom, najviše 2000 znakova; za prazan popis vraća {@code null}. */
    public String generateMessage(List<UnsatisfiedRequirement> unsatisfied) {
        if (unsatisfied.isEmpty()) {
            return null;
        }
        List<String> parts = unsatisfied.stream().map(RequirementComplianceEvaluator::describe).toList();
        for (int shown = parts.size(); shown > 0; shown--) {
            String message = compose(parts, shown);
            if (message.length() <= MAX_MESSAGE_LENGTH) {
                return message;
            }
        }
        return compose(parts, 0);
    }

    private static String describe(UnsatisfiedRequirement item) {
        ApplicationRequirement requirement = item.requirement();
        String label = "„" + requirement.getLabel() + "” – ";
        if (item.attachedCount() == 0) {
            return label + "nedostaje (priložite 1 do " + requirement.getMaxCount() + ")";
        }
        return label + "priloženo " + item.attachedCount() + ", dopušteno najviše " + requirement.getMaxCount();
    }

    private static String compose(List<String> parts, int shown) {
        StringBuilder message = new StringBuilder(PREFIX).append(String.join("; ", parts.subList(0, shown)));
        int hidden = parts.size() - shown;
        if (hidden > 0) {
            message.append(shown > 0 ? "; " : "").append("… i još ").append(hidden).append(" stavki");
        }
        return message.append('.').toString();
    }
}
