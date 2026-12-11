package tn.health.dashboard.store;

import org.springframework.stereotype.Component;
import tn.health.dashboard.model.Models.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** Stockage en mémoire des données cliniques consolidées. */
@Component
public class DashboardStore {

    public final Map<String, Patient> patients = new ConcurrentHashMap<>();
    public final List<VitalSign> vitals = new CopyOnWriteArrayList<>();
    public final List<Alert> alerts = new CopyOnWriteArrayList<>();
    public final Map<String, List<Medication>> treatments = new ConcurrentHashMap<>();
    public final List<CareEvent> history = new CopyOnWriteArrayList<>();
    public final List<Intervention> interventions = new CopyOnWriteArrayList<>();

    private final AtomicLong seq = new AtomicLong(100);

    public String nextId(String prefix) {
        return prefix + "-" + seq.incrementAndGet();
    }

    public DashboardStore() {
        patients.put("P001", new Patient("P001", "Ahmed", "Ben Salah", 58, "Cardiologie", "Insuffisance cardiaque", "HIGH"));
        patients.put("P002", new Patient("P002", "Salma", "Trabelsi", 34, "Pneumologie", "Asthme sévère", "MEDIUM"));
        patients.put("P003", new Patient("P003", "Mohamed", "Gharbi", 71, "Cardiologie", "Hypertension et diabète", "CRITICAL"));
        patients.put("P004", new Patient("P004", "Leila", "Jaziri", 45, "Médecine interne", "Diabète de type 2", "LOW"));

        treatments.put("P001", List.of(new Medication("Bisoprolol", "5 mg", "1 fois par jour"), new Medication("Furosémide", "40 mg", "1 fois par jour")));
        treatments.put("P002", List.of(new Medication("Salbutamol", "100 µg", "2 bouffées si crise")));
        treatments.put("P003", List.of(new Medication("Amlodipine", "10 mg", "1 fois par jour"), new Medication("Metformine", "850 mg", "2 fois par jour")));
        treatments.put("P004", List.of(new Medication("Metformine", "500 mg", "2 fois par jour")));

        // Constantes de base
        int[][] base = {{78, 96, 37, 128, 82}, {84, 97, 37, 118, 76}, {88, 94, 37, 150, 94}, {72, 98, 37, 122, 79}};
        String[] ids = {"P001", "P002", "P003", "P004"};
        for (int i = 0; i < ids.length; i++) {
            for (int k = 4; k >= 1; k--) {
                vitals.add(new VitalSign(ids[i], base[i][0] + k, base[i][1], 36.8 + 0.1 * (k % 3), base[i][3], base[i][4],
                        Instant.now().minusSeconds(600L * k).toString()));
            }
        }

        String today = LocalDate.now().toString();
        history.add(new CareEvent("H-1", "P001", "CONSULTATION", LocalDate.now().minusDays(60).toString(), "Consultation de cardiologie, ajustement du traitement"));
        history.add(new CareEvent("H-2", "P001", "EXAMEN", LocalDate.now().minusDays(45).toString(), "ECG : rythme sinusal, signes d'hypertrophie ventriculaire"));
        history.add(new CareEvent("H-3", "P002", "HOSPITALISATION", LocalDate.now().minusDays(120).toString(), "Crise d'asthme sévère, 2 jours en pneumologie"));
        history.add(new CareEvent("H-4", "P003", "EXAMEN", LocalDate.now().minusDays(30).toString(), "Bilan glycémique : HbA1c 8,1 %"));
        history.add(new CareEvent("H-5", "P003", "CONSULTATION", LocalDate.now().minusDays(10).toString(), "Contrôle tensionnel, TA 160/95"));
        history.add(new CareEvent("H-6", "P004", "CONSULTATION", today, "Suivi diabète, bilan biologique prescrit"));
    }
}
