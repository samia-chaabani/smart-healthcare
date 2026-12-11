package tn.health.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.health.auth.model.UserAccount;
import tn.health.auth.model.UserRole;
import tn.health.auth.repo.UserAccountRepository;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DemoUserInitializer implements CommandLineRunner {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() != 0) return;

        List<DemoAccount> accounts = List.of(
                new DemoAccount("P001", "DEMO_PATIENT_P001_PASSWORD", UserRole.PATIENT, "P001"),
                new DemoAccount("P002", "DEMO_PATIENT_P002_PASSWORD", UserRole.PATIENT, "P002"),
                new DemoAccount("P003", "DEMO_PATIENT_P003_PASSWORD", UserRole.PATIENT, "P003"),
                new DemoAccount("P004", "DEMO_PATIENT_P004_PASSWORD", UserRole.PATIENT, "P004"),
                new DemoAccount("praticien1", "DEMO_PRACTITIONER_1_PASSWORD", UserRole.PRATICIEN, null),
                new DemoAccount("praticien2", "DEMO_PRACTITIONER_2_PASSWORD", UserRole.PRATICIEN, null),
                new DemoAccount("admin", "DEMO_ADMIN_PASSWORD", UserRole.ADMIN, null));

        users.saveAll(accounts.stream().map(account -> {
            String rawPassword = environment.getRequiredProperty(account.passwordEnvironmentVariable());
            if (rawPassword.isBlank()) throw new IllegalStateException(account.passwordEnvironmentVariable() + " must not be blank");
            UserAccount user = new UserAccount();
            user.setUsername(account.username().toLowerCase(java.util.Locale.ROOT));
            user.setPasswordHash(passwordEncoder.encode(rawPassword));
            user.setRole(account.role());
            user.setPatientId(account.patientId());
            return user;
        }).toList());
    }

    private record DemoAccount(String username, String passwordEnvironmentVariable, UserRole role, String patientId) {}
}
