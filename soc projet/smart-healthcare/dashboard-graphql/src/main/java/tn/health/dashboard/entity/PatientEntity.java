package tn.health.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dash_patient")
public class PatientEntity {
    @Id
    private String id;
    private String firstName;
    private String lastName;
    private int age;
    @Column(name = "hospital_service")
    private String service;
    private String pathologie;
    /** Niveau de risque de base : LOW | MEDIUM | HIGH | CRITICAL. */
    private String risk;

    protected PatientEntity() {}

    public PatientEntity(String id, String firstName, String lastName, int age, String service, String pathologie, String risk) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.age = age;
        this.service = service;
        this.pathologie = pathologie;
        this.risk = risk;
    }

    public String getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public int getAge() { return age; }
    public String getService() { return service; }
    public String getPathologie() { return pathologie; }
    public String getRisk() { return risk; }
}
