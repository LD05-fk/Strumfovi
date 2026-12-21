package hr.fer.artconnect.application.web;

import hr.fer.artconnect.application.domain.ApplicationStatus;
import hr.fer.artconnect.common.PageRequestParams;
import java.util.Set;

/** Parametri GET /me/applications; {@code status} smije doći više puta ili kao popis odvojen zarezom. */
public class MyApplicationsQueryParams extends PageRequestParams {
    private Set<ApplicationStatus> status;

    public Set<ApplicationStatus> getStatus() {
        return status;
    }

    public void setStatus(Set<ApplicationStatus> status) {
        this.status = status;
    }
}
