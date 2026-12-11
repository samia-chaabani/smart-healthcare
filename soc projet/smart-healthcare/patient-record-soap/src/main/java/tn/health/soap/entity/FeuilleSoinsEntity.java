package tn.health.soap.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Feuille de soins certifiée (entrée de l'historique médical certifié). */
@Entity
@Table(name = "soap_feuille", indexes = @Index(name = "idx_soap_feuille_patient", columnList = "patientId"))
public class FeuilleSoinsEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true, nullable = false)
    private String numero;
    @Column(nullable = false)
    private String patientId;
    private String dateActe;
    private String codeActe;
    private String libelle;
    @Column(precision = 12, scale = 3)
    private BigDecimal montantTotal;
    private int taux;
    @Column(precision = 12, scale = 3)
    private BigDecimal montantRembourse;
    private String medecinId;
    @Column(length = 100)
    private String signature;

    protected FeuilleSoinsEntity() {}

    public FeuilleSoinsEntity(String numero, String patientId, String dateActe, String codeActe, String libelle,
                              BigDecimal montantTotal, int taux, BigDecimal montantRembourse, String medecinId, String signature) {
        this.numero = numero;
        this.patientId = patientId;
        this.dateActe = dateActe;
        this.codeActe = codeActe;
        this.libelle = libelle;
        this.montantTotal = montantTotal;
        this.taux = taux;
        this.montantRembourse = montantRembourse;
        this.medecinId = medecinId;
        this.signature = signature;
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public String getPatientId() { return patientId; }
    public String getDateActe() { return dateActe; }
    public String getCodeActe() { return codeActe; }
    public String getLibelle() { return libelle; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public int getTaux() { return taux; }
    public BigDecimal getMontantRembourse() { return montantRembourse; }
    public String getMedecinId() { return medecinId; }
    public String getSignature() { return signature; }
}
