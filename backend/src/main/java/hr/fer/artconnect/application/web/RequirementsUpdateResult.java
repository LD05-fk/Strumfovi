package hr.fer.artconnect.application.web;

import java.util.List;

public record RequirementsUpdateResult(List<RequirementDto> data, int affectedApplications) {
}
