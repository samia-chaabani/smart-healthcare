package tn.health.portal.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.health.portal.model.Appointment;
import tn.health.portal.model.Slot;
import tn.health.portal.repo.AppointmentRepository;
import tn.health.portal.repo.PatientRepository;
import tn.health.portal.repo.SlotRepository;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    public static final String URGENCES = "Urgences";

    private final AppointmentRepository appointments;
    private final SlotRepository slots;
    private final PatientRepository patients;

    @Transactional
    public Appointment book(String patientId, Long slotId, String motif, boolean urgent) {
        if (!patients.existsById(patientId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable : " + patientId);
        }
        Slot slot = slots.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Créneau introuvable : " + slotId));
        if (slot.isBooked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Créneau déjà réservé");
        }
        slot.setBooked(true);
        slots.save(slot);

        Appointment a = new Appointment();
        a.setPatientId(patientId);
        a.setSlotId(slot.getId());
        a.setMedecinNom(slot.getMedecinNom());
        a.setSpecialite(slot.getSpecialite());
        a.setDateTime(slot.getStartTime());
        a.setMotif(motif);
        a.setStatus("CONFIRMED");
        a.setUrgent(urgent);
        return appointments.save(a);
    }

    /** Réserve automatiquement le premier créneau d'urgence disponible (en crée un si nécessaire). */
    @Transactional
    public Appointment bookUrgent(String patientId, String motif) {
        for (int attempt = 0; attempt < 3; attempt++) {
            Slot slot = slots.findFirstBySpecialiteAndBookedFalseOrderByStartTime(URGENCES).orElseGet(() ->
                    slots.save(new Slot("U01", "Dr. Équipe d'urgence", URGENCES, LocalDateTime.now().plusMinutes(15))));
            try {
                return book(patientId, slot.getId(), motif, true);
            } catch (ResponseStatusException e) {
                if (e.getStatusCode() != HttpStatus.CONFLICT) throw e;   // créneau pris entre-temps : on réessaie
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Aucun créneau d'urgence disponible");
    }

    @Transactional
    public Appointment update(Long id, Long newSlotId, String motif) {
        Appointment a = get(id);
        if (!"CONFIRMED".equals(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Rendez-vous annulé : modification impossible");
        }
        if (motif != null) a.setMotif(motif);
        if (newSlotId != null && !newSlotId.equals(a.getSlotId())) {
            Slot target = slots.findByIdForUpdate(newSlotId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Créneau introuvable : " + newSlotId));
            if (target.isBooked()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Créneau déjà réservé");
            release(a.getSlotId());
            target.setBooked(true);
            slots.save(target);
            a.setSlotId(target.getId());
            a.setMedecinNom(target.getMedecinNom());
            a.setSpecialite(target.getSpecialite());
            a.setDateTime(target.getStartTime());
        }
        return appointments.save(a);
    }

    @Transactional
    public void cancel(Long id) {
        Appointment a = get(id);
        if ("CANCELLED".equals(a.getStatus())) {
            return;   // idempotent : ne libère pas un créneau éventuellement re-réservé par un autre patient
        }
        release(a.getSlotId());
        a.setStatus("CANCELLED");
        appointments.save(a);
    }

    public Appointment get(Long id) {
        return appointments.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rendez-vous introuvable : " + id));
    }

    private void release(Long slotId) {
        slots.findByIdForUpdate(slotId).ifPresent(s -> { s.setBooked(false); slots.save(s); });
    }
}
