package tn.health.portal.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Créneau de consultation proposé par un médecin. */
@Entity @Data @NoArgsConstructor
public class Slot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String medecinId;
    private String medecinNom;
    private String specialite;
    private LocalDateTime startTime;
    private boolean booked;

    public Slot(String medecinId, String medecinNom, String specialite, LocalDateTime startTime) {
        this.medecinId = medecinId;
        this.medecinNom = medecinNom;
        this.specialite = specialite;
        this.startTime = startTime;
    }
}
