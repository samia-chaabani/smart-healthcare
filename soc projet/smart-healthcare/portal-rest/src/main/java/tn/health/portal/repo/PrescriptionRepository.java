package tn.health.portal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.portal.model.Prescription;

import java.util.List;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {
    List<Prescription> findByPatientIdOrderByDateDesc(String patientId);
}
