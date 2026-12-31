package tn.markethub.identity.internal.infra;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;
import tn.markethub.identity.internal.domain.AppUserEntity;
import tn.markethub.identity.internal.domain.AppUserRepository;

import java.util.Set;
import java.util.UUID;

/**
 * Creates the initial administrator from environment variables when the account does not exist yet.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrap(AppUserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.admin.email:}") String adminEmail,
                          @Value("${app.admin.password:}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            log.info("ADMIN_EMAIL/ADMIN_PASSWORD not set: skipping administrator bootstrap");
            return;
        }
        String email = adminEmail.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        AppUserEntity admin = new AppUserEntity(
                UUID.randomUUID(),
                email,
                passwordEncoder.encode(adminPassword),
                "Platform Administrator",
                UserStatus.ACTIVE,
                Set.of(UserRole.ADMIN)
        );
        userRepository.save(admin);
        log.info("Bootstrapped administrator account {}", email);
    }
}

