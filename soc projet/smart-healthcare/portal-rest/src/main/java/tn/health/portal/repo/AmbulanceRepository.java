package tn.health.portal.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.portal.model.AmbulanceDispatch;

public interface AmbulanceRepository extends JpaRepository<AmbulanceDispatch, Long> {}
