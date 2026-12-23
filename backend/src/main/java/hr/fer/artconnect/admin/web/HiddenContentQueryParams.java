package hr.fer.artconnect.admin.web;

import hr.fer.artconnect.common.PageRequestParams;

public class HiddenContentQueryParams extends PageRequestParams {
    private HiddenContentType type;

    public HiddenContentType getType() {
        return type;
    }

    public void setType(HiddenContentType type) {
        this.type = type;
    }
}
