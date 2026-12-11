package tn.health.soap.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.soap.entity.FeuilleSoinsEntity;

import java.util.List;

public interface FeuilleSoinsRepository extends JpaRepository<FeuilleSoinsEntity, Long> {
    List<FeuilleSoinsEntity> findByPatientIdOrderByIdAsc(String patientId);
}
