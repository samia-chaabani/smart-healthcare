package tn.health.portal.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity @Data @NoArgsConstructor
public class Prescription {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String patientId;
    private String medecinNom;
    private LocalDate date;
    private String medicament;
    private String posologie;
    private String duree;

    public Prescription(String patientId, String medecinNom, LocalDate date, String medicament, String posologie, String duree) {
        this.patientId = patientId;
        this.medecinNom = medecinNom;
        this.date = date;
        this.medicament = medicament;
        this.posologie = posologie;
        this.duree = duree;
    }
}
