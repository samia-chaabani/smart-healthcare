package tn.health.portal;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.health.portal.model.Patient;
import tn.health.portal.model.Prescription;
import tn.health.portal.model.Slot;
import tn.health.portal.repo.PatientRepository;
import tn.health.portal.repo.PrescriptionRepository;
import tn.health.portal.repo.SlotRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final PatientRepository patients;
    private final SlotRepository slots;
    private final PrescriptionRepository prescriptions;

    @Override
    public void run(String... args) {
        if (patients.count() > 0) {
            return;   // base déjà remplie (PostgreSQL persistant) : on ne réinsère pas les données de démonstration
        }
        patients.saveAll(List.of(
                new Patient("P001", "Ben Salah", "Ahmed", "08123456", "1968-04-12", "ahmed.bensalah@mail.tn", "+216 20 111 001", "12 rue de Marseille, Tunis", "CNAM-100001"),
                new Patient("P002", "Trabelsi", "Salma", "09234567", "1992-09-03", "salma.trabelsi@mail.tn", "+216 20 111 002", "5 avenue Habib Bourguiba, La Marsa", "CNAM-100002"),
                new Patient("P003", "Gharbi", "Mohamed", "05345678", "1955-01-27", "m.gharbi@mail.tn", "+216 20 111 003", "28 rue de Carthage, Ariana", "CNAM-100003"),
                new Patient("P004", "Jaziri", "Leila", "07456789", "1981-11-19", "leila.jaziri@mail.tn", "+216 20 111 004", "3 rue Ibn Khaldoun, Ben Arous", "CNAM-100004")));

        String[][] doctors = {
                {"D01", "Dr. Karim Mansour", "Cardiologie"},
                {"D02", "Dr. Nadia Bouzid", "Pneumologie"},
                {"D03", "Dr. Samir Hamdi", "Médecine générale"}};
        List<Slot> all = new ArrayList<>();
        for (int day = 1; day <= 3; day++) {
            for (String[] d : doctors) {
                for (int hour = 9; hour <= 12; hour++) {
                    all.add(new Slot(d[0], d[1], d[2], LocalDateTime.of(LocalDate.now().plusDays(day), LocalTime.of(hour, 0))));
                }
            }
        }
        for (int i = 1; i <= 4; i++) {
            all.add(new Slot("U01", "Dr. Équipe d'urgence", "Urgences", LocalDateTime.now().plusMinutes(20L * i)));
        }
        slots.saveAll(all);

        prescriptions.saveAll(List.of(
                new Prescription("P001", "Dr. Karim Mansour", LocalDate.now().minusDays(40), "Bisoprolol 5 mg", "1 comprimé le matin", "3 mois"),
                new Prescription("P001", "Dr. Karim Mansour", LocalDate.now().minusDays(40), "Furosémide 40 mg", "1 comprimé le matin", "3 mois"),
                new Prescription("P002", "Dr. Nadia Bouzid", LocalDate.now().minusDays(15), "Salbutamol 100 µg", "2 bouffées si crise", "1 mois"),
                new Prescription("P003", "Dr. Karim Mansour", LocalDate.now().minusDays(20), "Amlodipine 10 mg", "1 comprimé par jour", "3 mois"),
                new Prescription("P003", "Dr. Samir Hamdi", LocalDate.now().minusDays(20), "Metformine 850 mg", "1 comprimé matin et soir", "3 mois"),
                new Prescription("P004", "Dr. Samir Hamdi", LocalDate.now().minusDays(8), "Metformine 500 mg", "1 comprimé matin et soir", "2 mois")));
    }
}
