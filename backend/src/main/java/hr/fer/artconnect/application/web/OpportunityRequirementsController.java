package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.service.RequirementsService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.common.ErrorCode;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.V1 + "/opportunities/{opportunityId}/requirements")
public class OpportunityRequirementsController {
    private final RequirementsService requirements;

    public OpportunityRequirementsController(RequirementsService requirements) {
        this.requirements = requirements;
    }

    @GetMapping
    public RequirementsResponse get(@PathVariable String opportunityId) {
        return requirements.get(parseOpportunityId(opportunityId));
    }

    @PutMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public RequirementsUpdateResult replace(@PathVariable String opportunityId,
            @Valid @RequestBody RequirementsUpdate input) {
        return requirements.replace(parseOpportunityId(opportunityId), input);
    }

    private UUID parseOpportunityId(String opportunityId) {
        try {
            UUID id = UUID.fromString(opportunityId);
            if (!id.toString().equalsIgnoreCase(opportunityId)) {
                throw new IllegalArgumentException();
            }
            return id;
        } catch (IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Prilika nije pronađena.");
        }
    }
}
