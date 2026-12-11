package tn.health.auth.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.health.auth.model.UserAccount;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
}
