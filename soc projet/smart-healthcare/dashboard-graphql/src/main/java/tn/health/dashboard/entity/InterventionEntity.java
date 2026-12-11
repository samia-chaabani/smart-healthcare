package tn.health.dashboard.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "dash_intervention")
public class InterventionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Instant createdAt;
    private String status;
    private boolean insuranceCovered;
    private Integer reimbursementRate;
    private String appointmentId;
    private String ambulanceId;
    private String patientId;
    private String alertId;

    protected InterventionEntity() {}

    public InterventionEntity(Instant createdAt, String status, boolean insuranceCovered, Integer reimbursementRate,
                              String appointmentId, String ambulanceId, String patientId, String alertId) {
        this.createdAt = createdAt;
        this.status = status;
        this.insuranceCovered = insuranceCovered;
        this.reimbursementRate = reimbursementRate;
        this.appointmentId = appointmentId;
        this.ambulanceId = ambulanceId;
        this.patientId = patientId;
        this.alertId = alertId;
    }

    public Long getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public String getStatus() { return status; }
    public boolean isInsuranceCovered() { return insuranceCovered; }
    public Integer getReimbursementRate() { return reimbursementRate; }
    public String getAppointmentId() { return appointmentId; }
    public String getAmbulanceId() { return ambulanceId; }
    public String getPatientId() { return patientId; }
    public String getAlertId() { return alertId; }
}
