package tn.health.portal.repo;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.health.portal.model.Slot;

import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {
    /** Verrou pessimiste : empêche deux réservations simultanées du même créneau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Slot s where s.id = :id")
    Optional<Slot> findByIdForUpdate(@Param("id") Long id);

    List<Slot> findByBookedFalseOrderByStartTime();
    Optional<Slot> findFirstBySpecialiteAndBookedFalseOrderByStartTime(String specialite);
}
