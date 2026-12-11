package tn.health.portal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.portal.model.Appointment;

import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByPatientIdOrderByDateTime(String patientId);
}
