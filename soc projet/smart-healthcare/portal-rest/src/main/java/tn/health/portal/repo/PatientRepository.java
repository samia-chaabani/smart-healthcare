package tn.health.portal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.portal.model.Patient;

public interface PatientRepository extends JpaRepository<Patient, String> {}
