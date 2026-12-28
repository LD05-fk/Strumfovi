package hr.fer.artconnect.result.web;

import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.result.service.ResultService;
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
@RequestMapping(ApiPaths.V1 + "/opportunities/{opportunityId}/results")
public class ResultsController {
    private final ResultService results;

    public ResultsController(ResultService results) {
        this.results = results;
    }

    @PutMapping
    @PreAuthorize("hasRole('ORGANIZER')")
    public Results publishResults(@PathVariable UUID opportunityId, @Valid @RequestBody ResultsInput input) {
        return results.publish(opportunityId, input);
    }

    @GetMapping
    public Results getResults(@PathVariable UUID opportunityId) {
        return results.get(opportunityId);
    }
}
