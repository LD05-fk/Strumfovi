package hr.fer.artconnect.admin.web;

import hr.fer.artconnect.admin.service.ContentModerationService;
import hr.fer.artconnect.admin.service.HiddenContentService;
import hr.fer.artconnect.common.ApiPaths;
import hr.fer.artconnect.common.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.V1 + "/admin")
public class AdminContentController {
    private final ContentModerationService moderation;
    private final HiddenContentService hiddenContent;

    public AdminContentController(ContentModerationService moderation, HiddenContentService hiddenContent) {
        this.moderation = moderation;
        this.hiddenContent = hiddenContent;
    }

    @GetMapping("/hidden-content")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<HiddenContent> getHiddenContent(@Valid @ModelAttribute HiddenContentQueryParams params) {
        return hiddenContent.list(params);
    }

    @PostMapping("/opportunities/{opportunityId}/hide")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> hideOpportunity(@PathVariable UUID opportunityId) {
        moderation.hideOpportunity(opportunityId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/opportunities/{opportunityId}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> restoreOpportunity(@PathVariable UUID opportunityId) {
        moderation.restoreOpportunity(opportunityId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/artworks/{artworkId}/hide")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> hideArtwork(@PathVariable UUID artworkId) {
        moderation.hideArtwork(artworkId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/artworks/{artworkId}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> restoreArtwork(@PathVariable UUID artworkId) {
        moderation.restoreArtwork(artworkId);
        return ResponseEntity.noContent().build();
    }
}
