package tn.health.soap.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Acte médical coté en lettre-clé, avec son tarif de base et son taux de remboursement. */
@Entity
@Table(name = "soap_acte")
public class ActeCoteEntity {
    @Id
    private String code;
    private String libelle;
    @Column(precision = 12, scale = 3)
    private BigDecimal tarif;
    private int taux;

    protected ActeCoteEntity() {}

    public ActeCoteEntity(String code, String libelle, BigDecimal tarif, int taux) {
        this.code = code;
        this.libelle = libelle;
        this.tarif = tarif;
        this.taux = taux;
    }

    public String getCode() { return code; }
    public String getLibelle() { return libelle; }
    public BigDecimal getTarif() { return tarif; }
    public int getTaux() { return taux; }
}
