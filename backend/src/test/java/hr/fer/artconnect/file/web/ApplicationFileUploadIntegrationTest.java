package hr.fer.artconnect.file.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import hr.fer.artconnect.file.domain.StoredFileRepository;
import hr.fer.artconnect.support.IntegrationTestBase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class ApplicationFileUploadIntegrationTest extends IntegrationTestBase {
    private static final byte[] JPEG = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0x00};
    private static final byte[] PNG = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00
    };
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};

    @TempDir
    static Path storageRoot;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    StoredFileRepository storedFiles;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("artconnect.storage.root", () -> storageRoot.toString());
    }

    @Test
    void artistMozeUcitatiJpegPngIPdf() throws Exception {
        loginAs("ARTIST");

        upload("slika.jpg", JPEG).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/jpeg"))
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith("/api/v1/files/")));
        upload("slika.png", PNG).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"));
        upload("dokument.png", PDF).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("application/pdf"));

        assertThat(storedFiles.count()).isEqualTo(3);
        assertThat(storedFiles.findAll()).allSatisfy(file ->
                assertThat(Files.exists(storageRoot.resolve(file.getStorageKey()))).isTrue());
    }

    @Test
    void prazanFajlIPunMmissingPartVraca400() throws Exception {
        loginAs("ARTIST");
        mockMvc.perform(multipart("/api/v1/files")
                        .file(new MockMultipartFile("file", "prazno.jpg",
                                "application/octet-stream", new byte[0]))
                        .with(withCsrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(multipart("/api/v1/files").with(withCsrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void anonimniIPostiganaulogaVracaju401Odnosno403() throws Exception {
        mockMvc.perform(multipart("/api/v1/files")
                        .file(part("slika.jpg", JPEG))
                        .with(anonymous())
                        .with(withCsrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        loginAs("ORGANIZER");
        mockMvc.perform(multipart("/api/v1/files")
                        .file(part("slika.jpg", JPEG))
                        .with(withCsrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        loginOnboarding();
        mockMvc.perform(multipart("/api/v1/files")
                        .file(part("slika.jpg", JPEG))
                        .with(withCsrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ONBOARDING_REQUIRED"));
    }

    @Test
    void unsupportedITodayLargeVracaju415IOdnosno413() throws Exception {
        loginAs("ARTIST");

        upload("gif.jpg", "GIF89a".getBytes())
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_FILE_TYPE"));
        upload("program.jpg", "MZ".getBytes())
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_FILE_TYPE"));

        jdbc.update("UPDATE system_settings SET value = '102400' WHERE key = 'upload.application.maxImageBytes'");
        jdbc.update("UPDATE system_settings SET value = '102400' WHERE key = 'upload.application.maxPdfBytes'");

        byte[] jpegTooLarge = new byte[102401];
        jpegTooLarge[0] = (byte) 0xff;
        jpegTooLarge[1] = (byte) 0xd8;
        jpegTooLarge[2] = (byte) 0xff;
        upload("velika.jpg", jpegTooLarge)
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error.code").value("FILE_TOO_LARGE"));

        byte[] pdfTooLarge = new byte[102401];
        System.arraycopy(PDF, 0, pdfTooLarge, 0, PDF.length);
        upload("veliki.pdf", pdfTooLarge)
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.error.code").value("FILE_TOO_LARGE"));
    }

    private org.springframework.test.web.servlet.ResultActions upload(String name, byte[] content)
            throws Exception {
        return mockMvc.perform(multipart("/api/v1/files")
                .file(part(name, content))
                .with(withCsrf()));
    }

    private MockMultipartFile part(String name, byte[] content) {
        return new MockMultipartFile("file", name, "application/octet-stream", content);
    }
}
