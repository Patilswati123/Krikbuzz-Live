package com.krikbuzz.config;

import com.krikbuzz.entity.Role;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.simulator.BallPersistenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final BallPersistenceService ballPersistenceService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String demoMatchId;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;

    public DataInitializer(
            BallPersistenceService ballPersistenceService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.simulator.demo-match-id:demo}") String demoMatchId,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.admin.name:Krikbuzz Admin}") String adminName
    ) {
        this.ballPersistenceService = ballPersistenceService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.demoMatchId = demoMatchId;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.adminName = adminName;
    }

    @Override
    public void run(ApplicationArguments args) {
        ballPersistenceService.ensureDemoMatchExists(demoMatchId);
        log.info("Ensured live demo match '{}' exists in database", demoMatchId);

        if (adminEmail != null && !adminEmail.isBlank() && adminPassword != null && !adminPassword.isBlank()) {
            String normalized = adminEmail.trim().toLowerCase();
            if (!userRepository.existsByEmailIgnoreCase(normalized)) {
                User admin = new User(normalized, passwordEncoder.encode(adminPassword), adminName, Role.ADMIN);
                userRepository.save(admin);
                log.info("Seeded ADMIN account for {}", normalized);
            }
        }
    }
}
