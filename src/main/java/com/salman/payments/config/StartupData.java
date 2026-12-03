package com.salman.payments.config;

import com.salman.payments.model.Account;
import com.salman.payments.model.AccountType;
import com.salman.payments.model.Role;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.AppUserRepository;
import com.salman.payments.service.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Creates the two system accounts, and an admin user if credentials are configured. */
@Component
public class StartupData implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupData.class);

    private final AccountRepository accountRepository;
    private final AppUserRepository userRepository;
    private final AuthService authService;
    private final String adminEmail;
    private final String adminPassword;

    public StartupData(AccountRepository accountRepository, AppUserRepository userRepository, AuthService authService,
                       @Value("${payments.admin.email:}") String adminEmail,
                       @Value("${payments.admin.password:}") String adminPassword) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.authService = authService;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (accountRepository.findFirstByType(AccountType.EXTERNAL_FUNDING).isEmpty()) {
            accountRepository.save(new Account("SYS-FUNDING", null, AccountType.EXTERNAL_FUNDING));
        }
        if (accountRepository.findFirstByType(AccountType.EXTERNAL_PAYOUTS).isEmpty()) {
            accountRepository.save(new Account("SYS-PAYOUTS", null, AccountType.EXTERNAL_PAYOUTS));
        }
        if (!adminEmail.isBlank() && !adminPassword.isBlank() && !userRepository.existsByEmail(adminEmail.toLowerCase())) {
            authService.createUser(adminEmail, adminPassword, "Administrator", Role.ADMIN);
            log.info("Created admin user {}", adminEmail);
        }
    }
}
