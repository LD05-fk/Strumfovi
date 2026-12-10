package hr.fer.artconnect.application.domain;

import hr.fer.artconnect.opportunity.domain.Opportunity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "application_requirements")
public class ApplicationRequirement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    private Opportunity opportunity;

    @Column(nullable = false, length = 200)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private RequirementType type;

    @Column(nullable = false)
    private short maxCount = 1;

    @Column(nullable = false)
    private boolean required = true;

    @Column(nullable = false)
    private short position;

    protected ApplicationRequirement() {}

    public static ApplicationRequirement create(Opportunity opportunity, String label, RequirementType type,
            short maxCount, boolean required, short position) {
        ApplicationRequirement requirement = new ApplicationRequirement();
        requirement.opportunity = opportunity;
        requirement.label = label;
        requirement.type = type;
        requirement.maxCount = maxCount;
        requirement.required = required;
        requirement.position = position;
        return requirement;
    }

    public void updateDetails(String label, RequirementType type, short maxCount, boolean required, short position) {
        this.label = label;
        this.type = type;
        this.maxCount = maxCount;
        this.required = required;
        this.position = position;
    }

    public UUID getId() {
        return id;
    }

    public Opportunity getOpportunity() {
        return opportunity;
    }

    public String getLabel() {
        return label;
    }

    public RequirementType getType() {
        return type;
    }

    public short getMaxCount() {
        return maxCount;
    }

    public boolean isRequired() {
        return required;
    }

    public short getPosition() {
        return position;
    }
}
