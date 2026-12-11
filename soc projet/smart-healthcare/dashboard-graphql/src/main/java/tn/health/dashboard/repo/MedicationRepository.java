package tn.health.dashboard.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.MedicationEntity;

import java.util.List;

public interface MedicationRepository extends JpaRepository<MedicationEntity, Long> {
    List<MedicationEntity> findByPatientIdOrderByIdAsc(String patientId);
}
