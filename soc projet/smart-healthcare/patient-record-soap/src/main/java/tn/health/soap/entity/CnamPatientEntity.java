package tn.health.soap.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Assuré social : droits CNAM d'un patient. */
@Entity
@Table(name = "soap_patient")
public class CnamPatientEntity {
    @Id
    private String id;
    private String nom;
    private String vignette;
    private boolean droitsActifs;
    private String regime;
    private String validite;

    protected CnamPatientEntity() {}

    public CnamPatientEntity(String id, String nom, String vignette, boolean droitsActifs, String regime, String validite) {
        this.id = id;
        this.nom = nom;
        this.vignette = vignette;
        this.droitsActifs = droitsActifs;
        this.regime = regime;
        this.validite = validite;
    }

    public String getId() { return id; }
    public String getNom() { return nom; }
    public String getVignette() { return vignette; }
    public boolean isDroitsActifs() { return droitsActifs; }
    public String getRegime() { return regime; }
    public String getValidite() { return validite; }
}
