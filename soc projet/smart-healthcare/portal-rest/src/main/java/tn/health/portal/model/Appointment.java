package tn.health.portal.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity @Data @NoArgsConstructor
public class Appointment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String patientId;
    private Long slotId;
    private String medecinNom;
    private String specialite;
    private LocalDateTime dateTime;
    private String motif;
    private String status;   // CONFIRMED | CANCELLED
    private boolean urgent;
}
