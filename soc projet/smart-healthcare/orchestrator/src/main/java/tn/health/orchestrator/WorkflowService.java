package tn.health.orchestrator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.health.orchestrator.client.DashboardClient;
import tn.health.orchestrator.client.PortalClient;
import tn.health.orchestrator.client.SoapClient;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Processus métier : prise en charge automatisée d'une alerte médicale à domicile.
 * 1. gRPC    : réception de l'alerte critique (déjà faite par AlertSubscriber)
 * 2. SOAP    : vérification des droits CNAM et émission de la feuille de soins
 * 3. REST    : créneau d'urgence et/ou envoi d'une ambulance
 * 4. GraphQL : fiche d'intervention enrichie pour le tableau de bord du médecin
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final SoapClient soap;
    private final PortalClient portal;
    private final DashboardClient dashboard;
    private final InterventionStore store;

    public InterventionRecord handle(AlertEvent alert) {
        InterventionRecord rec = new InterventionRecord();
        rec.setId("WF-" + UUID.randomUUID().toString().substring(0, 8));
        rec.setCreatedAt(Instant.now().toString());
        rec.setPatientId(alert.patientId());
        rec.setPatientName(alert.patientId());
        rec.setAlertType(alert.type());
        rec.setSeverity(alert.severity());
        rec.setMessage(alert.message());
        boolean critical = "CRITICAL".equals(alert.severity());

        // 1. gRPC
        rec.step("Alerte reçue", "gRPC", true, alert.type() + " : " + alert.message());

        // Profil patient (REST) : nécessaire pour la vignette CNAM et l'adresse
        String vignette = null;
        try {
            Map<String, Object> patient = portal.patient(alert.patientId());
            vignette = (String) patient.get("codeVignetteCNAM");
            rec.setPatientName(patient.get("prenom") + " " + patient.get("nom"));
            rec.step("Profil patient", "REST", true, rec.getPatientName() + ", " + patient.get("adresse"));
        } catch (Exception e) {
            rec.step("Profil patient", "REST", false, e.getMessage());
        }

        // 2. SOAP : droits d'assurance
        boolean covered = false;
        try {
            Map<String, String> r = soap.call("verifierDroitsCNAM", Map.of(
                    "patientId", alert.patientId(),
                    "codeVignetteCNAM", vignette == null ? "" : vignette,
                    "codeActe", "URG"));
            covered = Boolean.parseBoolean(r.get("droitsOuverts"));
            rec.setInsuranceCovered(covered);
            if (covered) rec.setReimbursementRate(Integer.valueOf(r.get("tauxRemboursement")));
            rec.step("Vérification des droits CNAM", "SOAP", covered, r.get("motif"));
        } catch (Exception e) {
            rec.step("Vérification des droits CNAM", "SOAP", false, "Service indisponible : " + e.getMessage());
        }

        // 3. REST : créneau d'urgence et/ou ambulance
        String motif = alert.type() + " - " + alert.message();
        if (covered) {
            try {
                Map<String, Object> appt = portal.urgentAppointment(alert.patientId(), motif);
                rec.setAppointmentId(String.valueOf(appt.get("id")));
                rec.step("Créneau d'urgence réservé", "REST", true, "Rendez-vous " + appt.get("id") + " à " + appt.get("dateTime"));
            } catch (Exception e) {
                rec.step("Créneau d'urgence réservé", "REST", false, e.getMessage());
            }
            try {
                Map<String, String> fds = soap.call("emettreFeuilleDeSoins", Map.of(
                        "patientId", alert.patientId(), "codeActe", "URG", "medecinId", "U01", "dateActe", ""));
                rec.step("Feuille de soins émise", "SOAP", true, fds.get("numeroFeuille") + ", reste à charge " + fds.get("resteACharge") + " TND");
            } catch (Exception e) {
                rec.step("Feuille de soins émise", "SOAP", false, e.getMessage());
            }
        }
        if (critical) {
            try {
                Map<String, Object> amb = portal.dispatchAmbulance(alert.patientId(), motif);
                rec.setAmbulanceId(String.valueOf(amb.get("id")));
                rec.step("Ambulance envoyée", "REST", true, "Dispatch " + amb.get("id") + " vers " + amb.get("adresse"));
            } catch (Exception e) {
                rec.step("Ambulance envoyée", "REST", false, e.getMessage());
            }
        }
        rec.setStatus(statusOf(covered, critical, rec));

        // 4. GraphQL : fiche d'intervention enrichie
        try {
            Map<String, Object> vital = new HashMap<>();
            vital.put("heartRate", alert.heartRate());
            vital.put("spo2", alert.spo2());
            vital.put("temperature", alert.temperature());
            vital.put("systolic", alert.systolic());
            vital.put("diastolic", alert.diastolic());

            Map<String, Object> alertInput = new HashMap<>();
            alertInput.put("patientId", alert.patientId());
            alertInput.put("type", alert.type());
            alertInput.put("severity", alert.severity());
            alertInput.put("message", alert.message());
            alertInput.put("vital", vital);
            String dashboardAlertId = dashboard.recordAlert(alertInput);

            Map<String, Object> input = new HashMap<>();
            input.put("patientId", alert.patientId());
            input.put("alertId", dashboardAlertId);
            input.put("insuranceCovered", covered);
            input.put("reimbursementRate", rec.getReimbursementRate());
            input.put("appointmentId", rec.getAppointmentId());
            input.put("ambulanceId", rec.getAmbulanceId());
            input.put("status", rec.getStatus());
            rec.setSheet(dashboard.createIntervention(input));
            rec.step("Fiche d'intervention consolidée", "GraphQL", true, "Disponible sur le tableau de bord du médecin");
        } catch (Exception e) {
            rec.step("Fiche d'intervention consolidée", "GraphQL", false, e.getMessage());
        }

        log.info("Workflow {} terminé : {}", rec.getId(), rec.getStatus());
        store.publish(rec);
        return rec;
    }

    /** Alertes non critiques : simple enregistrement dans le tableau de bord. */
    public void recordOnly(AlertEvent alert) {
        try {
            Map<String, Object> input = new HashMap<>();
            input.put("patientId", alert.patientId());
            input.put("type", alert.type());
            input.put("severity", alert.severity());
            input.put("message", alert.message());
            dashboard.recordAlert(input);
        } catch (Exception e) {
            log.warn("Alerte non critique non enregistrée : {}", e.getMessage());
        }
    }

    private static String statusOf(boolean covered, boolean critical, InterventionRecord rec) {
        if (rec.getAmbulanceId() != null && covered) return "AMBULANCE_ET_CRENEAU";
        if (rec.getAmbulanceId() != null) return "AMBULANCE_SANS_COUVERTURE";
        if (rec.getAppointmentId() != null) return "CRENEAU_URGENCE_RESERVE";
        return critical ? "ECHEC_PRISE_EN_CHARGE" : "A_VALIDER_PAR_ADMINISTRATION";
    }
}
