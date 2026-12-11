package tn.health.dashboard.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.dashboard.entity.PatientEntity;

public interface PatientRepository extends JpaRepository<PatientEntity, String> {}
