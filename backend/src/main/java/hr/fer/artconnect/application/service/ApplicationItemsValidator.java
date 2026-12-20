package hr.fer.artconnect.application.service;

import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.web.ApplicationItemInput;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import hr.fer.artconnect.file.domain.FilePurpose;
import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provjerava stavke prijave prema zahtjevima prilike pri predaji i dopuni. Sve greške skuplja i vraća
 * odjednom kao jedan 400 VALIDATION_ERROR (format polja opisan je u docs/api/applications.md).
 */
@Component
public class ApplicationItemsValidator {
    static final int MAX_TEXT_LENGTH = 5000;
    static final int MAX_URL_LENGTH = 1024;

    private final StoredFileRepository files;
    private final ArtworkRepository artworks;
    private final ApplicationItemRepository applicationItems;
    private final SettingsService settings;

    public ApplicationItemsValidator(StoredFileRepository files, ArtworkRepository artworks,
            ApplicationItemRepository applicationItems, SettingsService settings) {
        this.files = files;
        this.artworks = artworks;
        this.applicationItems = applicationItems;
        this.settings = settings;
    }

    /**
     * @param requirements zahtjevi prilike na koju se umjetnik prijavljuje
     * @param currentApplicationId prijava koja se dopunjuje, ili {@code null} pri predaji
     */
    @Transactional(readOnly = true)
    public void validate(List<ApplicationRequirement> requirements, List<ApplicationItemInput> items,
            UUID artistId, UUID currentApplicationId) {
        Map<UUID, ApplicationRequirement> requirementsById = requirements.stream()
                .collect(Collectors.toMap(ApplicationRequirement::getId, Function.identity()));
        Map<UUID, StoredFile> filesById = files.findAllById(collect(items, ApplicationItemInput::fileId))
                .stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
        Map<UUID, Artwork> artworksById = artworks.findAllById(collect(items, ApplicationItemInput::artworkId))
                .stream().collect(Collectors.toMap(Artwork::getId, Function.identity()));
        Set<UUID> filesOfOtherApplications = filesOfOtherApplications(filesById.keySet(), currentApplicationId);

        List<FieldIssue> issues = new ArrayList<>();
        Map<UUID, Integer> countByRequirement = new HashMap<>();
        Set<UUID> seenFiles = new HashSet<>();
        Map<UUID, Set<UUID>> seenArtworksByRequirement = new HashMap<>();
        int fileCount = 0;

        for (int index = 0; index < items.size(); index++) {
            ApplicationItemInput item = items.get(index);
            String prefix = "items[" + index + "].";
            if (item.fileId() != null) {
                fileCount++;
            }

            if (item.requirementId() == null) {
                issues.add(new FieldIssue(prefix + "requirementId", "Zahtjev je obavezan."));
                continue;
            }
            ApplicationRequirement requirement = requirementsById.get(item.requirementId());
            if (requirement == null) {
                issues.add(new FieldIssue(prefix + "requirementId", "Zahtjev ne pripada ovoj prilici."));
                continue;
            }
            countByRequirement.merge(requirement.getId(), 1, Integer::sum);

            String expected = valueProperty(requirement.getType());
            if (!checkSingleValue(item, expected, requirement.getType(), prefix, issues)) {
                continue;
            }
            switch (requirement.getType()) {
                case TEXT -> checkText(item.textValue(), prefix, issues);
                case LINK -> checkUrl(item.urlValue(), prefix, issues);
                case IMAGES, PDF -> checkFile(filesById.get(item.fileId()), requirement.getType(), artistId,
                        filesOfOtherApplications, prefix, issues);
                case PORTFOLIO_WORKS -> checkArtwork(artworksById.get(item.artworkId()), artistId, prefix, issues);
            }
            if (item.fileId() != null && !seenFiles.add(item.fileId())) {
                issues.add(new FieldIssue(prefix + "fileId", "Ista datoteka ne smije biti priložena više puta."));
            }
            if (item.artworkId() != null && !seenArtworksByRequirement
                    .computeIfAbsent(requirement.getId(), id -> new HashSet<>()).add(item.artworkId())) {
                issues.add(new FieldIssue(prefix + "artworkId",
                        "Isto djelo ne smije biti priloženo više puta uz isti zahtjev."));
            }
        }

        for (ApplicationRequirement requirement : requirements) {
            int count = countByRequirement.getOrDefault(requirement.getId(), 0);
            String field = "requirements." + requirement.getId();
            if (count > requirement.getMaxCount()) {
                issues.add(new FieldIssue(field, "„" + requirement.getLabel() + "” dopušta najviše "
                        + requirement.getMaxCount() + " stavki, priloženo je " + count + "."));
            }
            if (requirement.isRequired() && count == 0) {
                issues.add(new FieldIssue(field, "„" + requirement.getLabel() + "” je obavezno priložiti."));
            }
        }

        int maxFiles = settings.getUploadLimits().applicationMaxFiles();
        if (fileCount > maxFiles) {
            issues.add(new FieldIssue("items", "Prijava smije imati najviše " + maxFiles
                    + " datoteka, priloženo je " + fileCount + "."));
        }

        if (!issues.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Prijava nije ispravna.", issues);
        }
    }

    private Set<UUID> filesOfOtherApplications(Set<UUID> fileIds, UUID currentApplicationId) {
        if (fileIds.isEmpty()) {
            return Set.of();
        }
        Set<UUID> linked = new HashSet<>();
        for (ApplicationItem item : applicationItems.findAllByFile_IdIn(fileIds)) {
            if (!item.getApplication().getId().equals(currentApplicationId)) {
                linked.add(item.getFile().getId());
            }
        }
        return linked;
    }

    private static boolean checkSingleValue(ApplicationItemInput item, String expected, RequirementType type,
            String prefix, List<FieldIssue> issues) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("textValue", item.textValue());
        values.put("urlValue", item.urlValue());
        values.put("fileId", item.fileId());
        values.put("artworkId", item.artworkId());

        boolean ok = true;
        for (var entry : values.entrySet()) {
            if (entry.getValue() != null && !entry.getKey().equals(expected)) {
                issues.add(new FieldIssue(prefix + entry.getKey(),
                        "Za vrstu " + type + " dopušteno je samo polje " + expected + "."));
                ok = false;
            }
        }
        if (values.get(expected) == null) {
            issues.add(new FieldIssue(prefix + expected, "Vrijednost je obavezna."));
            ok = false;
        }
        return ok;
    }

    private static void checkText(String text, String prefix, List<FieldIssue> issues) {
        if (text.isEmpty() || text.length() > MAX_TEXT_LENGTH) {
            issues.add(new FieldIssue(prefix + "textValue",
                    "Tekst mora imati od 1 do " + MAX_TEXT_LENGTH + " znakova."));
        }
    }

    private static void checkUrl(String url, String prefix, List<FieldIssue> issues) {
        if (url.length() > MAX_URL_LENGTH) {
            issues.add(new FieldIssue(prefix + "urlValue",
                    "Poveznica smije imati najviše " + MAX_URL_LENGTH + " znakova."));
        } else if (!isHttpUrl(url)) {
            issues.add(new FieldIssue(prefix + "urlValue",
                    "Poveznica mora biti potpuna adresa koja počinje s http:// ili https://."));
        }
    }

    private static boolean isHttpUrl(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }

    private static void checkFile(StoredFile file, RequirementType type, UUID artistId,
            Set<UUID> filesOfOtherApplications, String prefix, List<FieldIssue> issues) {
        String field = prefix + "fileId";
        if (file == null || !file.getOwner().getId().equals(artistId)) {
            issues.add(new FieldIssue(field, "Datoteka nije pronađena."));
        } else if (file.getPurpose() != FilePurpose.APPLICATION_ATTACHMENT) {
            issues.add(new FieldIssue(field, "Datoteka nije učitana kao prilog prijave."));
        } else if (!contentTypeMatches(type, file.getContentType())) {
            issues.add(new FieldIssue(field, type == RequirementType.PDF
                    ? "Datoteka mora biti PDF." : "Datoteka mora biti slika JPEG ili PNG."));
        } else if (filesOfOtherApplications.contains(file.getId())) {
            issues.add(new FieldIssue(field, "Datoteka je već priložena uz drugu prijavu."));
        }
    }

    private static boolean contentTypeMatches(RequirementType type, String contentType) {
        return type == RequirementType.PDF
                ? "application/pdf".equals(contentType)
                : "image/jpeg".equals(contentType) || "image/png".equals(contentType);
    }

    private static void checkArtwork(Artwork artwork, UUID artistId, String prefix, List<FieldIssue> issues) {
        if (artwork == null || !artwork.getArtist().getId().equals(artistId) || artwork.isHiddenByAdmin()) {
            issues.add(new FieldIssue(prefix + "artworkId", "Djelo nije pronađeno."));
        }
    }

    private static String valueProperty(RequirementType type) {
        return switch (type) {
            case TEXT -> "textValue";
            case LINK -> "urlValue";
            case IMAGES, PDF -> "fileId";
            case PORTFOLIO_WORKS -> "artworkId";
        };
    }

    private static Set<UUID> collect(List<ApplicationItemInput> items, Function<ApplicationItemInput, UUID> id) {
        return items.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
