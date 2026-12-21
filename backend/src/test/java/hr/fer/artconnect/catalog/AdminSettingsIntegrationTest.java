package hr.fer.artconnect.catalog;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.support.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminSettingsIntegrationTest extends IntegrationTestBase {
    private static final String ADMIN_SETTINGS_PATH = "/api/v1/admin/settings";
    private static final String PUBLIC_SETTINGS_PATH = "/api/v1/settings/public";

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void resetUploadSettings() {
        jdbc.update("UPDATE system_settings SET value = '5242880', updated_by = NULL "
                + "WHERE key = 'upload.artwork.maxImageBytes'");
        jdbc.update("UPDATE system_settings SET value = '3', updated_by = NULL "
                + "WHERE key = 'upload.artwork.maxImagesPerArtwork'");
        jdbc.update("UPDATE system_settings SET value = '5242880', updated_by = NULL "
                + "WHERE key = 'upload.application.maxImageBytes'");
        jdbc.update("UPDATE system_settings SET value = '10485760', updated_by = NULL "
                + "WHERE key = 'upload.application.maxPdfBytes'");
        jdbc.update("UPDATE system_settings SET value = '10', updated_by = NULL "
                + "WHERE key = 'upload.application.maxFiles'");
    }

    @AfterEach
    void clearUpdatedBy() {
        jdbc.update("UPDATE system_settings SET updated_by = NULL WHERE key LIKE 'upload.%'");
    }

    @Test
    void administratorMozeCitatiIMijenjatiPostavkeKojeOdmahVrijedeJavno() throws Exception {
        UUID adminId = loginAs("ADMIN");

        mockMvc.perform(get(ADMIN_SETTINGS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artworkMaxImageBytes").value(5242880))
                .andExpect(jsonPath("$.artworkMaxImages").value(3))
                .andExpect(jsonPath("$.applicationMaxImageBytes").value(5242880))
                .andExpect(jsonPath("$.applicationMaxPdfBytes").value(10485760))
                .andExpect(jsonPath("$.applicationMaxFiles").value(10));

        mockMvc.perform(put(ADMIN_SETTINGS_PATH).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson(102400, 10, 52428800, 20971520, 30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artworkMaxImageBytes").value(102400))
                .andExpect(jsonPath("$.artworkMaxImages").value(10))
                .andExpect(jsonPath("$.applicationMaxImageBytes").value(52428800))
                .andExpect(jsonPath("$.applicationMaxPdfBytes").value(20971520))
                .andExpect(jsonPath("$.applicationMaxFiles").value(30));

        mockMvc.perform(get(ADMIN_SETTINGS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artworkMaxImageBytes").value(102400));
        mockMvc.perform(get(PUBLIC_SETTINGS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artworkMaxImageBytes").value(102400))
                .andExpect(jsonPath("$.artworkMaxImages").value(10))
                .andExpect(jsonPath("$.applicationMaxImageBytes").value(52428800))
                .andExpect(jsonPath("$.applicationMaxPdfBytes").value(20971520))
                .andExpect(jsonPath("$.applicationMaxFiles").value(30));

        UUID updatedBy = jdbc.queryForObject(
                "SELECT updated_by FROM system_settings WHERE key = 'upload.artwork.maxImageBytes'", UUID.class);
        org.assertj.core.api.Assertions.assertThat(updatedBy).isEqualTo(adminId);
    }

    @Test
    void vrijednostiIzvanGranicaVracajuDetaljPoPoljuBezPromjenePostavki() throws Exception {
        loginAs("ADMIN");

        Object[][] invalidLimits = {
                {"artworkMaxImageBytes", 102399, 3, 5242880, 10485760, 10},
                {"artworkMaxImageBytes", 52428801, 3, 5242880, 10485760, 10},
                {"artworkMaxImages", 5242880, 11, 5242880, 10485760, 10},
                {"artworkMaxImages", 5242880, 0, 5242880, 10485760, 10},
                {"applicationMaxImageBytes", 5242880, 3, 52428801, 10485760, 10},
                {"applicationMaxImageBytes", 5242880, 3, 102399, 10485760, 10},
                {"applicationMaxPdfBytes", 5242880, 3, 5242880, 102399, 10},
                {"applicationMaxPdfBytes", 5242880, 3, 5242880, 52428801, 10},
                {"applicationMaxFiles", 5242880, 3, 5242880, 10485760, 0},
                {"applicationMaxFiles", 5242880, 3, 5242880, 10485760, 31}
        };
        for (Object[] invalid : invalidLimits) {
            mockMvc.perform(put(ADMIN_SETTINGS_PATH).with(withCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(settingsJson((Number) invalid[1], (Number) invalid[2],
                                    (Number) invalid[3], (Number) invalid[4], (Number) invalid[5])))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.error.details[*].field").value(hasItem(invalid[0])));
        }

        mockMvc.perform(get(PUBLIC_SETTINGS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.artworkMaxImageBytes").value(5242880))
                .andExpect(jsonPath("$.artworkMaxImages").value(3))
                .andExpect(jsonPath("$.applicationMaxImageBytes").value(5242880))
                .andExpect(jsonPath("$.applicationMaxPdfBytes").value(10485760))
                .andExpect(jsonPath("$.applicationMaxFiles").value(10));
    }

    @Test
    void samoAdministratorMozePristupitiPostavkama() throws Exception {
        loginAs("ARTIST");
        mockMvc.perform(get(ADMIN_SETTINGS_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mockMvc.perform(put(ADMIN_SETTINGS_PATH).with(withCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson(5242880, 3, 5242880, 10485760, 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        mockMvc.perform(get(ADMIN_SETTINGS_PATH).with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ADMIN");
        mockMvc.perform(put(ADMIN_SETTINGS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsJson(5242880, 3, 5242880, 10485760, 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    private String settingsJson(Number artworkImageBytes, Number artworkImages,
            Number applicationImageBytes, Number applicationPdfBytes, Number applicationFiles) {
        return """
                {
                  "artworkMaxImageBytes": %s,
                  "artworkMaxImages": %s,
                  "applicationMaxImageBytes": %s,
                  "applicationMaxPdfBytes": %s,
                  "applicationMaxFiles": %s
                }
                """.formatted(artworkImageBytes, artworkImages, applicationImageBytes,
                applicationPdfBytes, applicationFiles);
    }
}
