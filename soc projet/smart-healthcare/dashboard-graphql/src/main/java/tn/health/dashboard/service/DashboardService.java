package tn.health.dashboard.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.health.dashboard.entity.AlertEntity;
import tn.health.dashboard.entity.CareEventEntity;
import tn.health.dashboard.entity.InterventionEntity;
import tn.health.dashboard.entity.PatientEntity;
import tn.health.dashboard.entity.VitalEntity;
import tn.health.dashboard.model.Models.Alert;
import tn.health.dashboard.model.Models.AlertInput;
import tn.health.dashboard.model.Models.CareEvent;
import tn.health.dashboard.model.Models.Intervention;
import tn.health.dashboard.model.Models.InterventionInput;
import tn.health.dashboard.model.Models.Medication;
import tn.health.dashboard.model.Models.Patient;
import tn.health.dashboard.model.Models.VitalInput;
import tn.health.dashboard.model.Models.VitalSign;
import tn.health.dashboard.repo.AlertRepository;
import tn.health.dashboard.repo.CareEventRepository;
import tn.health.dashboard.repo.InterventionRepository;
import tn.health.dashboard.repo.MedicationRepository;
import tn.health.dashboard.repo.PatientRepository;
import tn.health.dashboard.repo.VitalRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Accès aux données cliniques consolidées (PostgreSQL via JPA). Les identifiants GraphQL gardent leur préfixe (AL-, H-, INT-). */
@Service
@Transactional
public class DashboardService {

    /** Une alerte critique élève le risque affiché pendant cette durée. */
    private static final long CRITICAL_WINDOW_SECONDS = 30 * 60;

    private final PatientRepository patients;
    private final VitalRepository vitals;
    private final AlertRepository alerts;
    private final MedicationRepository medications;
    private final CareEventRepository careEvents;
    private final InterventionRepository interventions;

    public DashboardService(PatientRepository patients, VitalRepository vitals, AlertRepository alerts,
                            MedicationRepository medications, CareEventRepository careEvents,
                            InterventionRepository interventions) {
        this.patients = patients;
        this.vitals = vitals;
        this.alerts = alerts;
        this.medications = medications;
        this.careEvents = careEvents;
        this.interventions = interventions;
    }

    // ------------------------------------------------------------------ Lectures

    @Transactional(readOnly = true)
    public List<Patient> patients(String service, String pathologie, String risk) {
        return patients.findAll().stream()
                .map(this::toModel)
                .filter(p -> service == null || p.service().equalsIgnoreCase(service))
                .filter(p -> pathologie == null || p.pathologie().toLowerCase().contains(pathologie.toLowerCase()))
                .filter(p -> risk == null || p.risk().equalsIgnoreCase(risk))
                .sorted(Comparator.comparing(Patient::id))
                .toList();
    }

    @Transactional(readOnly = true)
    public Patient patient(String id) {
        return id == null ? null : patients.findById(id).map(this::toModel).orElse(null);
    }

    /** Constantes d'un patient, la plus récente en premier. */
    @Transactional(readOnly = true)
    public List<VitalSign> latestVitals(String patientId, int n) {
        if (n <= 0) return List.of();
        return vitals.findByPatientIdOrderByIdDesc(patientId, top(n)).stream().map(this::toModel).toList();
    }

    /** Les n dernières alertes d'un patient, de la plus ancienne à la plus récente. */
    @Transactional(readOnly = true)
    public List<Alert> alerts(String patientId, int n) {
        if (n <= 0) return List.of();
        List<AlertEntity> found = new ArrayList<>(alerts.findByPatientIdOrderByIdDesc(patientId, top(n)));
        Collections.reverse(found);
        return found.stream().map(this::toModel).toList();
    }

    @Transactional(readOnly = true)
    public List<Medication> treatment(String patientId) {
        return medications.findByPatientIdOrderByIdAsc(patientId).stream()
                .map(m -> new Medication(m.getName(), m.getDosage(), m.getFrequency()))
                .toList();
    }

    /** Historique de soins, le plus récent en premier. */
    @Transactional(readOnly = true)
    public List<CareEvent> history(String patientId, Integer limit, String type) {
        int n = limit == null ? 10 : limit;
        if (n <= 0) return List.of();
        List<CareEventEntity> found = type == null
                ? careEvents.findByPatientIdOrderByIdDesc(patientId, top(n))
                : careEvents.findByPatientIdAndEventTypeIgnoreCaseOrderByIdDesc(patientId, type, top(n));
        return found.stream().map(this::toModel).toList();
    }

    @Transactional(readOnly = true)
    public List<Intervention> interventions() {
        return interventions.findAllByOrderByIdDesc().stream().map(this::toModel).toList();
    }

    @Transactional(readOnly = true)
    public Intervention intervention(String id) {
        Long n = num(id);
        return n == null ? null : interventions.findById(n).map(this::toModel).orElse(null);
    }

    @Transactional(readOnly = true)
    public Alert alert(String id) {
        Long n = num(id);
        return n == null ? null : alerts.findById(n).map(this::toModel).orElse(null);
    }

    // ------------------------------------------------------------------ Écritures

    public Alert recordAlert(AlertInput input) {
        if (!patients.existsById(input.patientId())) {
            throw new IllegalArgumentException("Patient inconnu : " + input.patientId());
        }
        Instant now = Instant.now();
        AlertEntity saved = alerts.save(new AlertEntity(input.patientId(), input.type(), input.severity(), input.message(), now));
        if (input.vital() != null) {
            VitalInput v = input.vital();
            vitals.save(new VitalEntity(input.patientId(), v.heartRate(), v.spo2(), v.temperature(), v.systolic(), v.diastolic(), now.toString()));
        }
        return toModel(saved);
    }

    public Intervention createIntervention(InterventionInput input) {
        if (!patients.existsById(input.patientId())) {
            throw new IllegalArgumentException("Patient inconnu : " + input.patientId());
        }
        Instant now = Instant.now();
        InterventionEntity saved = interventions.save(new InterventionEntity(now, input.status(), input.insuranceCovered(),
                input.reimbursementRate(), input.appointmentId(), input.ambulanceId(), input.patientId(), input.alertId()));
        careEvents.save(new CareEventEntity(input.patientId(), "URGENCE", now.toString(),
                "Intervention d'urgence INT-" + saved.getId() + " : " + input.status()));
        return toModel(saved);
    }

    // ------------------------------------------------------------------ Conversions

    /** Le risque affiché est CRITICAL pendant 30 minutes après une alerte critique, puis redevient le risque de base. */
    private Patient toModel(PatientEntity p) {
        Instant limit = Instant.now().minusSeconds(CRITICAL_WINDOW_SECONDS);
        boolean recentCritical = alerts.existsByPatientIdAndSeverityIgnoreCaseAndCreatedAtAfter(p.getId(), "CRITICAL", limit);
        return new Patient(p.getId(), p.getFirstName(), p.getLastName(), p.getAge(), p.getService(), p.getPathologie(),
                recentCritical ? "CRITICAL" : p.getRisk());
    }

    private VitalSign toModel(VitalEntity v) {
        return new VitalSign(v.getPatientId(), v.getHeartRate(), v.getSpo2(), v.getTemperature(), v.getSystolic(), v.getDiastolic(), v.getRecordedAt());
    }

    private Alert toModel(AlertEntity a) {
        return new Alert("AL-" + a.getId(), a.getPatientId(), a.getAlertType(), a.getSeverity(), a.getMessage(), a.getCreatedAt().toString());
    }

    private CareEvent toModel(CareEventEntity c) {
        return new CareEvent("H-" + c.getId(), c.getPatientId(), c.getEventType(), c.getEventDate(), c.getDescription());
    }

    private Intervention toModel(InterventionEntity i) {
        return new Intervention("INT-" + i.getId(), i.getCreatedAt().toString(), i.getStatus(), i.isInsuranceCovered(),
                i.getReimbursementRate(), i.getAppointmentId(), i.getAmbulanceId(), i.getPatientId(), i.getAlertId());
    }

    private static Pageable top(int n) {
        return PageRequest.of(0, n);
    }

    /** "AL-12" devient 12 ; une valeur illisible donne null. */
    private static Long num(String id) {
        if (id == null) return null;
        String digits = id.replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 18) return null;
        return Long.valueOf(digits);
    }
}
