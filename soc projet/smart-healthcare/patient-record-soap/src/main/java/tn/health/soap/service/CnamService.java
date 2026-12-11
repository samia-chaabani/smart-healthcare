package tn.health.soap.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.health.soap.entity.ActeCoteEntity;
import tn.health.soap.entity.CnamPatientEntity;
import tn.health.soap.entity.FeuilleSoinsEntity;
import tn.health.soap.model.Messages.*;
import tn.health.soap.repo.ActeCoteRepository;
import tn.health.soap.repo.CnamPatientRepository;
import tn.health.soap.repo.FeuilleSoinsRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Simule le système institutionnel (CNAM / dossier patient certifié). Les données sont dans PostgreSQL. */
@Service
@Transactional
public class CnamService {

    private final CnamPatientRepository patients;
    private final ActeCoteRepository actes;
    private final FeuilleSoinsRepository feuilles;
    private final AtomicLong sequence = new AtomicLong(1000);

    public CnamService(CnamPatientRepository patients, ActeCoteRepository actes, FeuilleSoinsRepository feuilles) {
        this.patients = patients;
        this.actes = actes;
        this.feuilles = feuilles;
    }

    /** Données de démonstration, insérées une seule fois ; recale aussi le compteur des numéros de feuille. */
    public void initData() {
        if (patients.count() == 0) {
            patients.saveAll(List.of(
                    new CnamPatientEntity("P001", "Ahmed Ben Salah", "CNAM-100001", true, "CNAM-Filière publique", "2027-12-31"),
                    new CnamPatientEntity("P002", "Salma Trabelsi", "CNAM-100002", true, "CNAM-Filière privée", "2027-06-30"),
                    new CnamPatientEntity("P003", "Mohamed Gharbi", "CNAM-100003", false, "CNAM-Filière publique", "2025-12-31"),
                    new CnamPatientEntity("P004", "Leila Jaziri", "CNAM-100004", true, "CNAM-Remboursement", "2028-03-31")));
        }
        if (actes.count() == 0) {
            // Actes cotés en lettres-clés (taux de remboursement 80 % ou 50 %)
            actes.saveAll(List.of(
                    acte("C", "Consultation médecine générale (lettre-clé C)", "30.000", 80),
                    acte("CS", "Consultation médecin spécialiste (lettre-clé CS)", "45.000", 80),
                    acte("URG", "Consultation d'urgence", "60.000", 80),
                    acte("ECG", "Électrocardiogramme", "35.000", 80),
                    acte("K50", "Acte chirurgical K50", "150.000", 80),
                    acte("B100", "Analyses biologiques B100", "40.000", 50),
                    acte("Z20", "Radiologie Z20", "55.000", 50),
                    acte("AMM", "Kinésithérapie AMM", "20.000", 50)));
        }
        if (feuilles.count() == 0) {
            emettre("P001", "CS", "D01", "2026-09-12");
            emettre("P001", "ECG", "D01", "2026-09-12");
            emettre("P002", "C", "D03", "2026-10-03");
            emettre("P004", "B100", "D03", "2026-10-20");
        }
        sequence.set(1000 + feuilles.count());
    }

    private static ActeCoteEntity acte(String code, String libelle, String tarif, int taux) {
        return new ActeCoteEntity(code, libelle, new BigDecimal(tarif), taux);
    }

    @Transactional(readOnly = true)
    public VerifierDroitsResponse verifier(String patientId, String vignette, String codeActe) {
        CnamPatientEntity p = patients.findById(patientId).orElse(null);
        if (p == null) return new VerifierDroitsResponse(false, null, 0, "Patient inconnu");
        if (!p.getVignette().equals(vignette)) return new VerifierDroitsResponse(false, p.getRegime(), 0, "Code vignette CNAM invalide");
        if (!p.isDroitsActifs()) return new VerifierDroitsResponse(false, p.getRegime(), 0, "Droits expirés le " + p.getValidite());
        ActeCoteEntity a = actes.findById(codeActe).orElse(null);
        if (a == null) return new VerifierDroitsResponse(false, p.getRegime(), 0, "Acte non coté : " + codeActe);
        return new VerifierDroitsResponse(true, p.getRegime(), a.getTaux(), "Droits ouverts, prise en charge à " + a.getTaux() + " %");
    }

    public EmettreFeuilleResponse emettre(String patientId, String codeActe, String medecinId, String dateActe) {
        CnamPatientEntity p = patients.findById(patientId)
                .orElseThrow(() -> new DroitsException("Patient inconnu : " + patientId));
        if (!p.isDroitsActifs()) throw new DroitsException("Droits expirés, feuille de soins refusée");
        ActeCoteEntity a = actes.findById(codeActe)
                .orElseThrow(() -> new DroitsException("Acte non coté : " + codeActe));

        String date = (dateActe == null || dateActe.isBlank()) ? LocalDate.now().toString() : dateActe;
        BigDecimal rembourse = remboursement(a);
        String numero = "FDS-" + LocalDate.now().getYear() + "-" + sequence.incrementAndGet();
        String signature = sha256(numero + "|" + patientId + "|" + codeActe + "|" + a.getTarif());

        feuilles.save(new FeuilleSoinsEntity(numero, patientId, date, a.getCode(), a.getLibelle(), a.getTarif(),
                a.getTaux(), rembourse, medecinId, signature));

        EmettreFeuilleResponse r = new EmettreFeuilleResponse();
        r.setNumeroFeuille(numero);
        r.setPatientId(patientId);
        r.setCodeActe(a.getCode());
        r.setMontantTotal(a.getTarif());
        r.setTauxRemboursement(a.getTaux());
        r.setMontantRembourse(rembourse);
        r.setResteACharge(a.getTarif().subtract(rembourse));
        r.setStatut("CERTIFIEE");
        r.setSignatureCertifiee(signature);
        r.setDateEmission(date);
        return r;
    }

    @Transactional(readOnly = true)
    public ConsulterHistoriqueResponse historique(String patientId) {
        if (!patients.existsById(patientId)) throw new DroitsException("Patient inconnu : " + patientId);
        ConsulterHistoriqueResponse r = new ConsulterHistoriqueResponse();
        r.setPatientId(patientId);
        r.setActes(feuilles.findByPatientIdOrderByIdAsc(patientId).stream()
                .map(f -> new ActeMedical(f.getNumero(), f.getDateActe(), f.getCodeActe(), f.getLibelle(), f.getMontantTotal(),
                        f.getTaux(), f.getMontantRembourse(), f.getMedecinId(), f.getSignature()))
                .toList());
        return r;
    }

    @Transactional(readOnly = true)
    public ComparerGarantiesResponse comparer(String patientId, String codeA, String codeB) {
        if (!patients.existsById(patientId)) throw new DroitsException("Patient inconnu : " + patientId);
        Garantie ga = garantie(codeA);
        Garantie gb = garantie(codeB);
        ComparerGarantiesResponse r = new ComparerGarantiesResponse();
        r.setGarantieA(ga);
        r.setGarantieB(gb);
        r.setMeilleureCouverture(ga.getTauxRemboursement() == gb.getTauxRemboursement() ? "EQUIVALENTE"
                : ga.getTauxRemboursement() > gb.getTauxRemboursement() ? codeA : codeB);
        r.setEcartRemboursement(ga.getMontantRembourse().subtract(gb.getMontantRembourse()).abs());
        return r;
    }

    private Garantie garantie(String code) {
        ActeCoteEntity a = actes.findById(code).orElseThrow(() -> new DroitsException("Acte non coté : " + code));
        BigDecimal rembourse = remboursement(a);
        return new Garantie(a.getCode(), a.getLibelle(), a.getTarif(), a.getTaux(), rembourse, a.getTarif().subtract(rembourse));
    }

    private static BigDecimal remboursement(ActeCoteEntity a) {
        return a.getTarif().multiply(BigDecimal.valueOf(a.getTaux())).divide(BigDecimal.valueOf(100), 3, RoundingMode.HALF_UP);
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
