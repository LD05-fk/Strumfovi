package hr.fer.artconnect.application.domain;

import hr.fer.artconnect.artwork.domain.Artwork;
import hr.fer.artconnect.file.domain.StoredFile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Prilog prijave: odgovor na jedan zahtjev prilike. Baza dopušta najviše jednu vrijednost
 * (ck_app_items_one_value), a prazna stavka nastaje kad se obriše priložena datoteka ili djelo.
 */
@Entity
@Table(name = "application_items")
public class ApplicationItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requirement_id", nullable = false)
    private ApplicationRequirement requirement;

    @Column(columnDefinition = "text")
    private String textValue;

    @Column(length = 1024)
    private String urlValue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "artwork_id")
    private Artwork artwork;

    @Column(nullable = false)
    private short position;

    protected ApplicationItem() {}

    public static ApplicationItem ofText(Application application, ApplicationRequirement requirement,
            String textValue, short position) {
        ApplicationItem item = base(application, requirement, position);
        item.textValue = textValue;
        return item;
    }

    public static ApplicationItem ofUrl(Application application, ApplicationRequirement requirement,
            String urlValue, short position) {
        ApplicationItem item = base(application, requirement, position);
        item.urlValue = urlValue;
        return item;
    }

    public static ApplicationItem ofFile(Application application, ApplicationRequirement requirement,
            StoredFile file, short position) {
        ApplicationItem item = base(application, requirement, position);
        item.file = file;
        return item;
    }

    public static ApplicationItem ofArtwork(Application application, ApplicationRequirement requirement,
            Artwork artwork, short position) {
        ApplicationItem item = base(application, requirement, position);
        item.artwork = artwork;
        return item;
    }

    private static ApplicationItem base(Application application, ApplicationRequirement requirement, short position) {
        ApplicationItem item = new ApplicationItem();
        item.application = application;
        item.requirement = requirement;
        item.position = position;
        return item;
    }

    /** Stavka ostaje prazna kad se obriše priložena datoteka ili djelo. */
    public boolean hasValue() {
        return textValue != null || urlValue != null || file != null || artwork != null;
    }

    public UUID getId() {
        return id;
    }

    public Application getApplication() {
        return application;
    }

    public ApplicationRequirement getRequirement() {
        return requirement;
    }

    public String getTextValue() {
        return textValue;
    }

    public String getUrlValue() {
        return urlValue;
    }

    public StoredFile getFile() {
        return file;
    }

    public Artwork getArtwork() {
        return artwork;
    }

    public short getPosition() {
        return position;
    }
}
