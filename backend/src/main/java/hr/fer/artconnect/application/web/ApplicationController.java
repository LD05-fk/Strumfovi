package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.service.ApplicationSubmissionService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.common.ErrorCode;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {
    static final String APPLICATIONS_PATH = ApiPaths.V1 + "/applications";
    private final ApplicationSubmissionService submissions;

    public ApplicationController(ApplicationSubmissionService submissions) {
        this.submissions = submissions;
    }

    @PostMapping(ApiPaths.V1 + "/opportunities/{opportunityId}/applications")
    @PreAuthorize("hasRole('ARTIST')")
    public ResponseEntity<ApplicationDto> submit(@PathVariable String opportunityId,
            @Valid @RequestBody ApplicationInput input) {
        ApplicationDto created = submissions.submit(parseOpportunityId(opportunityId), input);
        return ResponseEntity.created(URI.create(APPLICATIONS_PATH + "/" + created.id())).body(created);
    }

    private static UUID parseOpportunityId(String opportunityId) {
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
