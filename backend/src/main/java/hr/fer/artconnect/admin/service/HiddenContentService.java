package hr.fer.artconnect.admin.service;

import hr.fer.artconnect.admin.domain.HiddenContentRepository;
import hr.fer.artconnect.admin.web.HiddenContent;
import hr.fer.artconnect.admin.web.HiddenContentQueryParams;
import hr.fer.artconnect.common.PageResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class HiddenContentService {
    private final HiddenContentRepository hiddenContent;
    private final HiddenContentMapper mapper;

    public HiddenContentService(HiddenContentRepository hiddenContent, HiddenContentMapper mapper) {
        this.hiddenContent = hiddenContent;
        this.mapper = mapper;
    }

    public PageResponse<HiddenContent> list(HiddenContentQueryParams params) {
        var page = hiddenContent.findHiddenContent(params.getType(), params.toPageable(Sort.unsorted()));
        return PageResponse.from(page.map(mapper::toHiddenContent));
    }
}
