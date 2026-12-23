package hr.fer.artconnect.admin;

import static org.assertj.core.api.Assertions.assertThat;

import hr.fer.artconnect.admin.domain.HiddenContentRow;
import hr.fer.artconnect.admin.service.HiddenContentMapper;
import hr.fer.artconnect.admin.web.HiddenContentType;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HiddenContentMapperTest {
    private static final OffsetDateTime HIDDEN_AT = OffsetDateTime.parse("2026-10-04T10:00:00Z");
    private final HiddenContentMapper mapper = new HiddenContentMapper();

    @Test
    void mapiraVlasnikaSkrivenogDjela() {
        UUID contentId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var row = new HiddenContentRow(HiddenContentType.ARTWORK, contentId, "Slika", ownerId,
                "Ana Umjetnica", "https://example.test/avatar.png", false, HIDDEN_AT);

        var result = mapper.toHiddenContent(row);

        assertThat(result.type()).isEqualTo(HiddenContentType.ARTWORK);
        assertThat(result.id()).isEqualTo(contentId);
        assertThat(result.title()).isEqualTo("Slika");
        assertThat(result.hiddenAt()).isEqualTo(HIDDEN_AT);
        assertThat(result.owner()).isEqualTo(
                new hr.fer.artconnect.application.web.ApplicationDto.UserSummary(
                        ownerId, "Ana Umjetnica", "https://example.test/avatar.png", false));
    }

    @Test
    void anonimiziraObrisanogVlasnika() {
        UUID ownerId = UUID.randomUUID();
        var row = new HiddenContentRow(HiddenContentType.OPPORTUNITY, UUID.randomUUID(), "Prilika",
                ownerId, "Ime prije brisanja", "https://example.test/avatar.png", true, HIDDEN_AT);

        var result = mapper.toHiddenContent(row);

        assertThat(result.owner()).isEqualTo(
                new hr.fer.artconnect.application.web.ApplicationDto.UserSummary(
                        ownerId, "Obrisani korisnik", null, true));
    }
}
