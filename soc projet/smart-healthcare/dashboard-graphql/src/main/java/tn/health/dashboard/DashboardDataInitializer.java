package tn.health.dashboard;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.health.dashboard.entity.CareEventEntity;
import tn.health.dashboard.entity.MedicationEntity;
import tn.health.dashboard.entity.PatientEntity;
import tn.health.dashboard.entity.VitalEntity;
import tn.health.dashboard.repo.CareEventRepository;
import tn.health.dashboard.repo.MedicationRepository;
import tn.health.dashboard.repo.PatientRepository;
import tn.health.dashboard.repo.VitalRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Données de démonstration, insérées une seule fois (la base PostgreSQL est persistante). */
@Component
public class DashboardDataInitializer implements CommandLineRunner {

    private final PatientRepository patients;
    private final MedicationRepository medications;
    private final VitalRepository vitals;
    private final CareEventRepository careEvents;

    public DashboardDataInitializer(PatientRepository patients, MedicationRepository medications,
                                    VitalRepository vitals, CareEventRepository careEvents) {
        this.patients = patients;
        this.medications = medications;
        this.vitals = vitals;
        this.careEvents = careEvents;
    }

    @Override
    public void run(String... args) {
        if (patients.count() > 0) {
            return;
        }
        patients.saveAll(List.of(
                new PatientEntity("P001", "Ahmed", "Ben Salah", 58, "Cardiologie", "Insuffisance cardiaque", "HIGH"),
                new PatientEntity("P002", "Salma", "Trabelsi", 34, "Pneumologie", "Asthme sévère", "MEDIUM"),
                new PatientEntity("P003", "Mohamed", "Gharbi", 71, "Cardiologie", "Hypertension et diabète", "CRITICAL"),
                new PatientEntity("P004", "Leila", "Jaziri", 45, "Médecine interne", "Diabète de type 2", "LOW")));

        medications.saveAll(List.of(
                new MedicationEntity("P001", "Bisoprolol", "5 mg", "1 fois par jour"),
                new MedicationEntity("P001", "Furosémide", "40 mg", "1 fois par jour"),
                new MedicationEntity("P002", "Salbutamol", "100 µg", "2 bouffées si crise"),
                new MedicationEntity("P003", "Amlodipine", "10 mg", "1 fois par jour"),
                new MedicationEntity("P003", "Metformine", "850 mg", "2 fois par jour"),
                new MedicationEntity("P004", "Metformine", "500 mg", "2 fois par jour")));

        // Constantes de base : fréquence cardiaque, SpO2, température, systolique, diastolique
        int[][] base = {{78, 96, 37, 128, 82}, {84, 97, 37, 118, 76}, {88, 94, 37, 150, 94}, {72, 98, 37, 122, 79}};
        String[] ids = {"P001", "P002", "P003", "P004"};
        for (int i = 0; i < ids.length; i++) {
            for (int k = 4; k >= 1; k--) {
                vitals.save(new VitalEntity(ids[i], base[i][0] + k, base[i][1], 36.8 + 0.1 * (k % 3), base[i][3], base[i][4],
                        Instant.now().minusSeconds(600L * k).toString()));
            }
        }

        careEvents.saveAll(List.of(
                new CareEventEntity("P001", "CONSULTATION", LocalDate.now().minusDays(60).toString(), "Consultation de cardiologie, ajustement du traitement"),
                new CareEventEntity("P001", "EXAMEN", LocalDate.now().minusDays(45).toString(), "ECG : rythme sinusal, signes d'hypertrophie ventriculaire"),
                new CareEventEntity("P002", "HOSPITALISATION", LocalDate.now().minusDays(120).toString(), "Crise d'asthme sévère, 2 jours en pneumologie"),
                new CareEventEntity("P003", "EXAMEN", LocalDate.now().minusDays(30).toString(), "Bilan glycémique : HbA1c 8,1 %"),
                new CareEventEntity("P003", "CONSULTATION", LocalDate.now().minusDays(10).toString(), "Contrôle tensionnel, TA 160/95"),
                new CareEventEntity("P004", "CONSULTATION", LocalDate.now().toString(), "Suivi diabète, bilan biologique prescrit")));
    }
}
