package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.service.ApplicationQueryService;
import hr.fer.artconnect.application.service.ApplicationSubmissionService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {
    static final String APPLICATIONS_PATH = ApiPaths.V1 + "/applications";
    private final ApplicationSubmissionService submissions;
    private final ApplicationQueryService queries;

    public ApplicationController(ApplicationSubmissionService submissions, ApplicationQueryService queries) {
        this.submissions = submissions;
        this.queries = queries;
    }

    @PostMapping(ApiPaths.V1 + "/opportunities/{opportunityId}/applications")
    @PreAuthorize("hasRole('ARTIST')")
    public ResponseEntity<ApplicationDto> submit(@PathVariable String opportunityId,
            @Valid @RequestBody ApplicationInput input) {
        ApplicationDto created = submissions.submit(parseId(opportunityId, "Prilika nije pronađena."), input);
        return ResponseEntity.created(URI.create(APPLICATIONS_PATH + "/" + created.id())).body(created);
    }

    @GetMapping(ApiPaths.V1 + "/me/applications")
    @PreAuthorize("hasRole('ARTIST')")
    public PageResponse<ApplicationSummaryDto> getMyApplications(
            @Valid @ModelAttribute MyApplicationsQueryParams params) {
        return queries.listMine(params);
    }

    @GetMapping(APPLICATIONS_PATH + "/{applicationId}")
    @PreAuthorize("hasAnyRole('ARTIST', 'ORGANIZER', 'ADMIN')")
    public ApplicationDto get(@PathVariable String applicationId) {
        return queries.get(parseId(applicationId, "Prijava nije pronađena."));
    }

    @PutMapping(APPLICATIONS_PATH + "/{applicationId}")
    @PreAuthorize("hasRole('ARTIST')")
    public ApplicationDto resubmit(@PathVariable String applicationId, @Valid @RequestBody ApplicationInput input) {
        return submissions.resubmit(parseId(applicationId, "Prijava nije pronađena."), input);
    }

    @PostMapping(APPLICATIONS_PATH + "/{applicationId}/withdraw")
    @PreAuthorize("hasRole('ARTIST')")
    public ApplicationDto withdraw(@PathVariable String applicationId) {
        return submissions.withdraw(parseId(applicationId, "Prijava nije pronađena."));
    }

    private static UUID parseId(String value, String notFoundMessage) {
        try {
            UUID id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException();
            }
            return id;
        } catch (IllegalArgumentException exception) {
            throw new ApiException(ErrorCode.NOT_FOUND, notFoundMessage);
        }
    }
}
