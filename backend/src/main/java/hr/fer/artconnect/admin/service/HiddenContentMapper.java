package hr.fer.artconnect.admin.service;

import hr.fer.artconnect.admin.domain.HiddenContentRow;
import hr.fer.artconnect.admin.web.HiddenContent;
import hr.fer.artconnect.application.web.ApplicationDto;
import org.springframework.stereotype.Component;

@Component
public class HiddenContentMapper {
    public HiddenContent toHiddenContent(HiddenContentRow row) {
        ApplicationDto.UserSummary owner = new ApplicationDto.UserSummary(
                row.ownerId(),
                row.ownerDeleted() ? "Obrisani korisnik" : row.ownerDisplayName(),
                row.ownerDeleted() ? null : row.ownerAvatarUrl(),
                row.ownerDeleted());
        return new HiddenContent(row.type(), row.id(), row.title(), owner, row.hiddenAt());
    }
}
