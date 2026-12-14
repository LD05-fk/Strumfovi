package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.RequirementType;
import java.util.UUID;

public record RequirementDto(UUID id, String label, RequirementType type, short maxCount,
        boolean required, short position) {
    public static RequirementDto from(ApplicationRequirement requirement) {
        return new RequirementDto(requirement.getId(), requirement.getLabel(), requirement.getType(),
                requirement.getMaxCount(), requirement.isRequired(), requirement.getPosition());
    }
}
