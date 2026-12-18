package hr.fer.artconnect.file.service;

import hr.fer.artconnect.auth.CurrentUserProvider;
import hr.fer.artconnect.auth.domain.User;
import hr.fer.artconnect.auth.domain.UserStatus;
import hr.fer.artconnect.catalog.service.SettingsService;
import hr.fer.artconnect.common.ApiException;
import hr.fer.artconnect.common.ErrorCode;
import hr.fer.artconnect.file.domain.StoredFile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ApplicationFileUploadService {
    private final CurrentUserProvider currentUser;
    private final SettingsService settings;
    private final FileStorageService storage;

    public ApplicationFileUploadService(CurrentUserProvider currentUser, SettingsService settings,
            FileStorageService storage) {
        this.currentUser = currentUser;
        this.settings = settings;
        this.storage = storage;
    }

    @Transactional
    public StoredFile upload(MultipartFile file) {
        User artist = currentUser.getCurrentUser();
        if (artist.getStatus() == UserStatus.BLOCKED) {
            throw new ApiException(ErrorCode.USER_BLOCKED, "Korisnički račun je blokiran.");
        }
        var limits = settings.getUploadLimits();
        return storage.storeApplicationAttachment(artist.getId(), file,
                limits.applicationMaxImageBytes(), limits.applicationMaxPdfBytes());
    }
}
