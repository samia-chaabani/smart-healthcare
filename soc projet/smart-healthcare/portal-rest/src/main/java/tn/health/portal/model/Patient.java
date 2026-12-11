package tn.health.portal.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity @Data @NoArgsConstructor @AllArgsConstructor
public class Patient {
    @Id private String id;
    private String nom;
    private String prenom;
    private String cin;
    private String dateNaissance;
    private String email;
    private String telephone;
    private String adresse;
    private String codeVignetteCNAM;
}
