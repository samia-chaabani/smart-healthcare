package tn.health.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "dash_vital", indexes = @Index(name = "idx_dash_vital_patient", columnList = "patientId"))
public class VitalEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String patientId;
    private int heartRate;
    private int spo2;
    private double temperature;
    private int systolic;
    private int diastolic;
    private String recordedAt;

    protected VitalEntity() {}

    public VitalEntity(String patientId, int heartRate, int spo2, double temperature, int systolic, int diastolic, String recordedAt) {
        this.patientId = patientId;
        this.heartRate = heartRate;
        this.spo2 = spo2;
        this.temperature = temperature;
        this.systolic = systolic;
        this.diastolic = diastolic;
        this.recordedAt = recordedAt;
    }

    public Long getId() { return id; }
    public String getPatientId() { return patientId; }
    public int getHeartRate() { return heartRate; }
    public int getSpo2() { return spo2; }
    public double getTemperature() { return temperature; }
    public int getSystolic() { return systolic; }
    public int getDiastolic() { return diastolic; }
    public String getRecordedAt() { return recordedAt; }
}
