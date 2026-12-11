package tn.health.dashboard.repo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.AlertEntity;

import java.time.Instant;
import java.util.List;

public interface AlertRepository extends JpaRepository<AlertEntity, Long> {
    List<AlertEntity> findByPatientIdOrderByIdDesc(String patientId, Pageable page);

    boolean existsByPatientIdAndSeverityIgnoreCaseAndCreatedAtAfter(String patientId, String severity, Instant after);
}
