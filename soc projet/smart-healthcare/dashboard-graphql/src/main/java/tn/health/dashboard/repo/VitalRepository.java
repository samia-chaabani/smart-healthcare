package tn.health.dashboard.repo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.VitalEntity;

import java.util.List;

public interface VitalRepository extends JpaRepository<VitalEntity, Long> {
    /** Constantes d'un patient, la plus récente en premier ; la taille vient du Pageable. */
    List<VitalEntity> findByPatientIdOrderByIdDesc(String patientId, Pageable page);
}
