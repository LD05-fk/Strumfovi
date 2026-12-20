package hr.fer.artconnect.application;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.application.domain.Application;
import hr.fer.artconnect.application.domain.ApplicationItem;
import hr.fer.artconnect.application.domain.ApplicationRequirement;
import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.application.domain.ApplicationStatusHistory;
import hr.fer.artconnect.application.domain.RequirementType;
import hr.fer.artconnect.application.service.ApplicationMapper;
import hr.fer.artconnect.application.web.ApplicationDto;
import hr.fer.artconnect.application.web.ApplicationItemDto;
import hr.fer.artconnect.application.service.RequirementComplianceEvaluator;
import hr.fer.artconnect.artwork.service.ArtworkMapper;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserRole;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.support.TestUsers;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

class ApplicationMapperTest {
    private final ApplicationMapper mapper =
            new ApplicationMapper(new ArtworkMapper(), new RequirementComplianceEvaluator());
    private final User organizer = user(UserRole.ORGANIZER, UserStatus.ACTIVE);
    private final User artist = user(UserRole.ARTIST, UserStatus.ACTIVE);
    private final ApplicationRequirement letter = requirement(RequirementType.TEXT);

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"SUBMITTED", "UNDER_REVIEW", "NEEDS_INFO"})
    void prijavaUObradiJavljaNezadovoljeneZahtjeve(ApplicationStatus status) {
        Application application = application(status);

        var dto = mapper.toDto(application, List.of(), List.of(letter), List.of(), Map.of());

        assertThat(dto.missingRequirementIds()).containsExactly(letter.getId());
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"ACCEPTED", "REJECTED", "WITHDRAWN"})
    void zavrsenaPrijavaNemaNezadovoljenihZahtjeva(ApplicationStatus status) {
        Application application = application(status);

        var dto = mapper.toDto(application, List.of(), List.of(letter), List.of(), Map.of());

        assertThat(dto.missingRequirementIds()).isEmpty();
    }

    @Test
    void bySystemOznacavaPrijelazBezKorisnika() {
        Application application = application(ApplicationStatus.SUBMITTED);
        var byArtist = ApplicationStatusHistory.record(application, null, ApplicationStatus.SUBMITTED, null, artist);
        var bySystem = ApplicationStatusHistory.record(application, ApplicationStatus.SUBMITTED,
                ApplicationStatus.NEEDS_INFO, "Dopunite prijavu.", null);

        var history = mapper.toDto(application, List.of(), List.of(), List.of(byArtist, bySystem), Map.of())
                .history();

        assertThat(history).extracting(ApplicationDto.StatusHistoryEntry::bySystem).containsExactly(false, true);
        assertThat(history.get(1).message()).isEqualTo("Dopunite prijavu.");
    }

    @Test
    void stavkaSObrisanimPrilogomImaNullIBrojiSeKaoNedostajuca() {
        Application application = application(ApplicationStatus.UNDER_REVIEW);
        ApplicationRequirement images = requirement(RequirementType.IMAGES);
        ApplicationRequirement works = requirement(RequirementType.PORTFOLIO_WORKS);
        ApplicationItem deletedFile = ApplicationItem.ofFile(application, images, null, (short) 0);
        ApplicationItem deletedArtwork = ApplicationItem.ofArtwork(application, works, null, (short) 0);

        var dto = mapper.toDto(application, List.of(deletedFile, deletedArtwork), List.of(images, works),
                List.of(), Map.of());

        assertThat(dto.items()).hasSize(2).allSatisfy(item -> {
            assertThat(item.file()).isNull();
            assertThat(item.artwork()).isNull();
        });
        assertThat(dto.items()).extracting(ApplicationItemDto::requirementId)
                .containsExactly(images.getId(), works.getId());
        assertThat(dto.missingRequirementIds()).containsExactly(images.getId(), works.getId());
    }

    @Test
    void obrisaniUmjetnikSePrikazujeAnonimno() {
        Application application = ApplicationQueryServiceTest.application(organizer,
                user(UserRole.ARTIST, UserStatus.DELETED));

        var summary = mapper.toSummary(application);

        assertThat(summary.artist().deleted()).isTrue();
        assertThat(summary.artist().displayName()).isEqualTo("Obrisani korisnik");
        assertThat(summary.artist().avatarUrl()).isNull();
        assertThat(summary.opportunity().title()).isEqualTo("Prilika");
    }

    private Application application(ApplicationStatus status) {
        Application application = ApplicationQueryServiceTest.application(organizer, artist);
        ReflectionTestUtils.setField(application, "status", status);
        return application;
    }

    private static ApplicationRequirement requirement(RequirementType type) {
        var requirement = ApplicationRequirement.create(null, type.name(), type, (short) 1, true, (short) 0);
        ReflectionTestUtils.setField(requirement, "id", UUID.randomUUID());
        return requirement;
    }

    private static User user(UserRole role, UserStatus status) {
        UUID id = UUID.randomUUID();
        return TestUsers.user(id, id.toString(), id + "@test.hr", role, status);
    }
}
