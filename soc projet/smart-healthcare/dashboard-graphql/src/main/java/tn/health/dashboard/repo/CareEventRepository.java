package tn.health.dashboard.repo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.CareEventEntity;

import java.util.List;

public interface CareEventRepository extends JpaRepository<CareEventEntity, Long> {
    List<CareEventEntity> findByPatientIdOrderByIdDesc(String patientId, Pageable page);

    List<CareEventEntity> findByPatientIdAndEventTypeIgnoreCaseOrderByIdDesc(String patientId, String eventType, Pageable page);
}
