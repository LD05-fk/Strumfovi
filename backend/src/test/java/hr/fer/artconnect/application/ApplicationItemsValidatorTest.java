package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationItemRepository;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.service.ApplicationItemsValidator;
import hr.fer.artconnect.application.web.ApplicationItemInput;
import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.artwork.domain.ArtworkRepository;
import hr.fer.artconnect.artwork.domain.ArtworkVisibility;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.catalog.web.UploadLimits;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.common.FieldIssue;
import hr.fer.artconnect.file.domain.FilePurpose;
import hr.fer.artconnect.file.domain.StoredFile;
import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ApplicationItemsValidatorTest {
    private static final int MAX_FILES = 3;

    private final StoredFileRepository files = mock(StoredFileRepository.class);
    private final ArtworkRepository artworks = mock(ArtworkRepository.class);
    private final ApplicationItemRepository applicationItems = mock(ApplicationItemRepository.class);
    private final SettingsService settings = mock(SettingsService.class);
    private final ApplicationItemsValidator validator =
            new ApplicationItemsValidator(files, artworks, applicationItems, settings);

    private final User artist = user();
    private final User otherArtist = user();
    private final List<StoredFile> storedFiles = new ArrayList<>();
    private final List<Artwork> storedArtworks = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(settings.getUploadLimits()).thenReturn(new UploadLimits(1, 1, 1, 1, MAX_FILES));
        when(files.findAllById(any())).thenReturn(storedFiles);
        when(artworks.findAllById(any())).thenReturn(storedArtworks);
        when(applicationItems.findAllByFile_IdIn(any())).thenReturn(List.of());
    }

    @Test
    void ispravnaPrijavaSaSvimVrstamaProlazi() {
        var text = requirement(RequirementType.TEXT, 1, true);
        var link = requirement(RequirementType.LINK, 1, true);
        var images = requirement(RequirementType.IMAGES, 2, true);
        var pdf = requirement(RequirementType.PDF, 1, true);
        var works = requirement(RequirementType.PORTFOLIO_WORKS, 2, true);

        assertValid(List.of(text, link, images, pdf, works), List.of(
                text(text, "  Motivacija  "),
                url(link, "https://example.org/rad"),
                file(images, file(artist, "image/jpeg")),
                file(images, file(artist, "image/png")),
                file(pdf, file(artist, "application/pdf")),
                artwork(works, artwork(artist, false))));
    }

    @Test
    void sveGreškeSeVraćajuOdjednom() {
        var text = requirement(RequirementType.TEXT, 1, true);
        var images = requirement(RequirementType.IMAGES, 1, true);
        UUID foreignFile = file(otherArtist, "image/jpeg");

        assertThat(fields(List.of(text, images), List.of(
                file(images, foreignFile), file(images, foreignFile))))
                .containsExactly("items[0].fileId", "items[1].fileId", "items[1].fileId",
                        "requirements." + text.getId(), "requirements." + images.getId());
    }

    @Test
    void zahtjevMoraPripadatiPrilici() {
        var text = requirement(RequirementType.TEXT, 1, false);
        var foreign = requirement(RequirementType.TEXT, 1, false);

        assertThat(fields(List.of(text), List.of(text(foreign, "x"))))
                .containsExactly("items[0].requirementId");
        assertThat(fields(List.of(text), List.of(new ApplicationItemInput(null, "x", null, null, null))))
                .containsExactly("items[0].requirementId");
    }

    @Test
    void vrijednostMoraOdgovaratiVrstiIBitiJedna() {
        var text = requirement(RequirementType.TEXT, 1, false);

        assertThat(fields(List.of(text), List.of(new ApplicationItemInput(text.getId(), null, null, null, null))))
                .containsExactly("items[0].textValue");
        assertThat(fields(List.of(text), List.of(
                new ApplicationItemInput(text.getId(), "x", "https://example.org", null, null))))
                .containsExactly("items[0].urlValue");
        assertThat(fields(List.of(text), List.of(
                new ApplicationItemInput(text.getId(), null, "https://example.org", null, null))))
                .containsExactly("items[0].urlValue", "items[0].textValue");
    }

    @Test
    void tekstNakonTrimaImaOd1Do5000Znakova() {
        var text = requirement(RequirementType.TEXT, 1, false);

        assertValid(List.of(text), List.of(text(text, "a".repeat(5000))));
        assertThat(fields(List.of(text), List.of(text(text, "a".repeat(5001)))))
                .containsExactly("items[0].textValue");
        assertThat(fields(List.of(text), List.of(text(text, "   ")))).containsExactly("items[0].textValue");
    }

    @Test
    void poveznicaJeHttpIliHttpsDoNajviše1024Znaka() {
        var link = requirement(RequirementType.LINK, 1, false);
        String base = "https://example.org/";

        assertValid(List.of(link), List.of(url(link, "http://example.org")));
        assertValid(List.of(link), List.of(url(link, base + "a".repeat(1024 - base.length()))));
        assertThat(fields(List.of(link), List.of(url(link, base + "a".repeat(1025 - base.length())))))
                .containsExactly("items[0].urlValue");
        assertThat(fields(List.of(link), List.of(url(link, "ftp://example.org"))))
                .containsExactly("items[0].urlValue");
        assertThat(fields(List.of(link), List.of(url(link, "example.org")))).containsExactly("items[0].urlValue");
    }

    @Test
    void datotekaMoraBitiVlastitiPrilogIspravnogTipa() {
        var images = requirement(RequirementType.IMAGES, 1, false);
        var pdf = requirement(RequirementType.PDF, 1, false);

        assertThat(fields(List.of(images), List.of(file(images, UUID.randomUUID()))))
                .containsExactly("items[0].fileId");
        assertThat(fields(List.of(images), List.of(file(images, file(otherArtist, "image/png")))))
                .containsExactly("items[0].fileId");
        assertThat(fields(List.of(images), List.of(
                file(images, file(artist, "image/png", FilePurpose.ARTWORK_IMAGE)))))
                .containsExactly("items[0].fileId");
        assertThat(fields(List.of(images), List.of(file(images, file(artist, "application/pdf")))))
                .containsExactly("items[0].fileId");
        assertThat(fields(List.of(pdf), List.of(file(pdf, file(artist, "image/jpeg")))))
                .containsExactly("items[0].fileId");
    }

    @Test
    void datotekaVezanaUzDruguPrijavuNijeDopuštena() {
        var images = requirement(RequirementType.IMAGES, 1, false);
        UUID fileId = file(artist, "image/png");
        Application other = application();
        Application current = application();

        when(applicationItems.findAllByFile_IdIn(any())).thenReturn(List.of(linked(other, images, fileId)));
        assertThat(fields(List.of(images), List.of(file(images, fileId)))).containsExactly("items[0].fileId");

        when(applicationItems.findAllByFile_IdIn(any())).thenReturn(List.of(linked(current, images, fileId)));
        assertThatCode(() -> validator.validate(List.of(images), List.of(file(images, fileId)),
                artist.getId(), current.getId())).doesNotThrowAnyException();
    }

    @Test
    void djeloMoraBitiVlastitoINeskrivenoBezPonavljanjaUzIstiZahtjev() {
        var works = requirement(RequirementType.PORTFOLIO_WORKS, 3, false);
        var otherWorks = requirement(RequirementType.PORTFOLIO_WORKS, 3, false);
        UUID own = artwork(artist, false);

        assertThat(fields(List.of(works), List.of(artwork(works, artwork(otherArtist, false)))))
                .containsExactly("items[0].artworkId");
        assertThat(fields(List.of(works), List.of(artwork(works, artwork(artist, true)))))
                .containsExactly("items[0].artworkId");
        assertThat(fields(List.of(works), List.of(artwork(works, UUID.randomUUID()))))
                .containsExactly("items[0].artworkId");
        assertThat(fields(List.of(works), List.of(artwork(works, own), artwork(works, own))))
                .containsExactly("items[1].artworkId");
        assertValid(List.of(works, otherWorks), List.of(artwork(works, own), artwork(otherWorks, own)));
    }

    @Test
    void brojStavkiPoZahtjevuNajvišeMaxCount() {
        var text = requirement(RequirementType.TEXT, 2, false);

        assertValid(List.of(text), List.of(text(text, "a"), text(text, "b")));
        assertThat(fields(List.of(text), List.of(text(text, "a"), text(text, "b"), text(text, "c"))))
                .containsExactly("requirements." + text.getId());
    }

    @Test
    void obavezanZahtjevTrebaStavkuANeobavezanNe() {
        var required = requirement(RequirementType.TEXT, 1, true);
        var optional = requirement(RequirementType.TEXT, 1, false);

        assertValid(List.of(optional), List.of());
        assertThat(fields(List.of(required), List.of())).containsExactly("requirements." + required.getId());
    }

    @Test
    void ukupnoDatotekaNajvišeMaxFiles() {
        var images = requirement(RequirementType.IMAGES, 10, false);

        List<ApplicationItemInput> atLimit = new ArrayList<>();
        for (int i = 0; i < MAX_FILES; i++) {
            atLimit.add(file(images, file(artist, "image/png")));
        }
        assertValid(List.of(images), atLimit);

        List<ApplicationItemInput> overLimit = new ArrayList<>(atLimit);
        overLimit.add(file(images, file(artist, "image/png")));
        assertThat(fields(List.of(images), overLimit)).containsExactly("items");
    }

    private void assertValid(List<ApplicationRequirement> requirements, List<ApplicationItemInput> items) {
        assertThatCode(() -> validator.validate(requirements, items, artist.getId(), null))
                .doesNotThrowAnyException();
    }

    private List<String> fields(List<ApplicationRequirement> requirements, List<ApplicationItemInput> items) {
        ApiException exception = catchThrowableOfType(ApiException.class,
                () -> validator.validate(requirements, items, artist.getId(), null));
        assertThat(exception).isNotNull();
        assertThat(exception.getCode()).isEqualTo(ErrorCode.VALIDATION_ERROR);
        return exception.getDetails().stream().map(FieldIssue::field).toList();
    }

    private static ApplicationRequirement requirement(RequirementType type, int maxCount, boolean required) {
        var requirement = ApplicationRequirement.create(null, "Zahtjev " + type, type, (short) maxCount,
                required, (short) 0);
        ReflectionTestUtils.setField(requirement, "id", UUID.randomUUID());
        return requirement;
    }

    private UUID file(User owner, String contentType) {
        return file(owner, contentType, FilePurpose.APPLICATION_ATTACHMENT);
    }

    private UUID file(User owner, String contentType, FilePurpose purpose) {
        var file = new StoredFile(owner, purpose, "prilog", contentType, 100, UUID.randomUUID().toString());
        ReflectionTestUtils.setField(file, "id", UUID.randomUUID());
        storedFiles.add(file);
        return file.getId();
    }

    private UUID artwork(User owner, boolean hiddenByAdmin) {
        var artwork = Artwork.create(owner, "Djelo", (short) 2020, "Ulje", null, null, ArtworkVisibility.PRIVATE);
        ReflectionTestUtils.setField(artwork, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(artwork, "hiddenByAdmin", hiddenByAdmin);
        storedArtworks.add(artwork);
        return artwork.getId();
    }

    private ApplicationItem linked(Application application, ApplicationRequirement requirement, UUID fileId) {
        StoredFile file = storedFiles.stream().filter(f -> f.getId().equals(fileId)).findFirst().orElseThrow();
        return ApplicationItem.ofFile(application, requirement, file, (short) 0);
    }

    private Application application() {
        Application application = Application.create(null, artist);
        ReflectionTestUtils.setField(application, "id", UUID.randomUUID());
        return application;
    }

    private static ApplicationItemInput text(ApplicationRequirement requirement, String value) {
        return new ApplicationItemInput(requirement.getId(), value, null, null, null);
    }

    private static ApplicationItemInput url(ApplicationRequirement requirement, String value) {
        return new ApplicationItemInput(requirement.getId(), null, value, null, null);
    }

    private static ApplicationItemInput file(ApplicationRequirement requirement, UUID fileId) {
        return new ApplicationItemInput(requirement.getId(), null, null, fileId, null);
    }

    private static ApplicationItemInput artwork(ApplicationRequirement requirement, UUID artworkId) {
        return new ApplicationItemInput(requirement.getId(), null, null, null, artworkId);
    }

    private static User user() {
        return TestUsers.user(UUID.randomUUID(), UUID.randomUUID().toString(), "a@test.hr",
                UserRole.ARTIST, UserStatus.ACTIVE);
    }
}
