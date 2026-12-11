package tn.health.soap.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.soap.entity.CnamPatientEntity;

public interface CnamPatientRepository extends JpaRepository<CnamPatientEntity, String> {}
