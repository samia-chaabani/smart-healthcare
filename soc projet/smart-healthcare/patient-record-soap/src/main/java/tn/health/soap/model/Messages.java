package tn.health.soap.model;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Messages JAXB alignés sur patient-record.xsd (mêmes noms et même ordre). */
public final class Messages {
    private Messages() {}

    // ---- verifierDroitsCNAM
    @Data @XmlRootElement(name = "verifierDroitsCNAMRequest") @XmlAccessorType(XmlAccessType.FIELD)
    public static class VerifierDroitsRequest {
        private String patientId;
        private String codeVignetteCNAM;
        private String codeActe;
    }

    @Data @NoArgsConstructor @AllArgsConstructor
    @XmlRootElement(name = "verifierDroitsCNAMResponse") @XmlAccessorType(XmlAccessType.FIELD)
    public static class VerifierDroitsResponse {
        private boolean droitsOuverts;
        private String regime;
        private int tauxRemboursement;
        private String motif;
    }

    // ---- emettreFeuilleDeSoins
    @Data @XmlRootElement(name = "emettreFeuilleDeSoinsRequest") @XmlAccessorType(XmlAccessType.FIELD)
    public static class EmettreFeuilleRequest {
        private String patientId;
        private String codeActe;
        private String medecinId;
        private String dateActe;
    }

    @Data @XmlRootElement(name = "emettreFeuilleDeSoinsResponse") @XmlAccessorType(XmlAccessType.FIELD)
    public static class EmettreFeuilleResponse {
        private String numeroFeuille;
        private String patientId;
        private String codeActe;
        private BigDecimal montantTotal;
        private int tauxRemboursement;
        private BigDecimal montantRembourse;
        private BigDecimal resteACharge;
        private String statut;
        private String signatureCertifiee;
        private String dateEmission;
    }

    // ---- consulterHistorique
    @Data @NoArgsConstructor @AllArgsConstructor
    @XmlType(name = "ActeMedical") @XmlAccessorType(XmlAccessType.FIELD)
    public static class ActeMedical {
        private String numeroFeuille;
        private String dateActe;
        private String codeActe;
        private String libelle;
        private BigDecimal montantTotal;
        private int tauxRemboursement;
        private BigDecimal montantRembourse;
        private String medecinId;
        private String signature;
    }

    @Data @XmlRootElement(name = "consulterHistoriqueRequest") @XmlAccessorType(XmlAccessType.FIELD)
    public static class ConsulterHistoriqueRequest {
        private String patientId;
    }

    @Data @XmlRootElement(name = "consulterHistoriqueResponse") @XmlAccessorType(XmlAccessType.FIELD)
    public static class ConsulterHistoriqueResponse {
        private String patientId;
        @XmlElement(name = "acte")
        private List<ActeMedical> actes = new ArrayList<>();
    }

    // ---- comparerGaranties
    @Data @NoArgsConstructor @AllArgsConstructor
    @XmlType(name = "Garantie") @XmlAccessorType(XmlAccessType.FIELD)
    public static class Garantie {
        private String codeActe;
        private String libelle;
        private BigDecimal tarifBase;
        private int tauxRemboursement;
        private BigDecimal montantRembourse;
        private BigDecimal resteACharge;
    }

    @Data @XmlRootElement(name = "comparerGarantiesRequest") @XmlAccessorType(XmlAccessType.FIELD)
    public static class ComparerGarantiesRequest {
        private String patientId;
        private String codeActeA;
        private String codeActeB;
    }

    @Data @XmlRootElement(name = "comparerGarantiesResponse") @XmlAccessorType(XmlAccessType.FIELD)
    public static class ComparerGarantiesResponse {
        private Garantie garantieA;
        private Garantie garantieB;
        private String meilleureCouverture;
        private BigDecimal ecartRemboursement;
    }
}
