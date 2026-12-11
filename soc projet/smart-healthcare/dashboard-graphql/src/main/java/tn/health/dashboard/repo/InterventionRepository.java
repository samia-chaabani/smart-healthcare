package tn.health.dashboard.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.InterventionEntity;

import java.util.List;

public interface InterventionRepository extends JpaRepository<InterventionEntity, Long> {
    List<InterventionEntity> findAllByOrderByIdDesc();
}
