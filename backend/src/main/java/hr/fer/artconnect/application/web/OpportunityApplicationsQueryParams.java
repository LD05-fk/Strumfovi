package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.common.PageRequestParams;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Parametri popisa prijava prilike; status se može ponoviti ili navesti zarezima. */
public class OpportunityApplicationsQueryParams extends PageRequestParams {
    @Size(min = 1, message = "Status ne smije biti prazan.")
    private Set<ApplicationStatus> status;
    private String sort;

    public Set<ApplicationStatus> getStatus() {
        return status;
    }

    public void setStatus(Set<ApplicationStatus> status) {
        this.status = status;
    }

    public String getSort() {
        return sort;
    }

    public void setSort(String sort) {
        this.sort = sort;
    }
}
