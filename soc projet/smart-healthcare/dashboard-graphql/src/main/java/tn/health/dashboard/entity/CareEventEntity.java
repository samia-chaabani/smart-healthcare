package tn.health.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "dash_care_event", indexes = @Index(name = "idx_dash_care_event_patient", columnList = "patientId"))
public class CareEventEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String patientId;
    private String eventType;
    private String eventDate;
    @Column(length = 500)
    private String description;

    protected CareEventEntity() {}

    public CareEventEntity(String patientId, String eventType, String eventDate, String description) {
        this.patientId = patientId;
        this.eventType = eventType;
        this.eventDate = eventDate;
        this.description = description;
    }

    public Long getId() { return id; }
    public String getPatientId() { return patientId; }
    public String getEventType() { return eventType; }
    public String getEventDate() { return eventDate; }
    public String getDescription() { return description; }
}
