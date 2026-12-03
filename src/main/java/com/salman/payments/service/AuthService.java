package com.salman.payments.service;

import com.salman.payments.dto.LoginRequest;
import com.salman.payments.dto.RegisterRequest;
import com.salman.payments.dto.TokenResponse;
import com.salman.payments.exception.EmailTakenException;
import com.salman.payments.exception.InvalidCredentialsException;
import com.salman.payments.model.Account;
import com.salman.payments.model.AccountType;
import com.salman.payments.model.AppUser;
import com.salman.payments.model.Role;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.AppUserRepository;
import com.salman.payments.security.TokenService;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository userRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    /** Checked against when the email doesn't exist, so response time doesn't reveal which emails are registered. */
    private final String dummyHash;

    public AuthService(AppUserRepository userRepository, AccountRepository accountRepository,
                       PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        AppUser user = createUser(req.email(), req.password(), req.fullName(), Role.USER);
        return tokenService.issue(user);
    }

    @Transactional
    public AppUser createUser(String email, String password, String fullName, Role role) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalized)) {
            throw new EmailTakenException("An account with this email already exists");
        }
        AppUser user = userRepository.save(new AppUser(normalized, passwordEncoder.encode(password), fullName.trim(), role));
        accountRepository.save(new Account(newAccountNumber(), user, AccountType.USER_WALLET));
        return user;
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        Optional<AppUser> user = userRepository.findByEmail(req.email().trim().toLowerCase(Locale.ROOT));
        String hash = user.map(AppUser::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(req.password(), hash);
        if (user.isEmpty() || !matches) {
            // Same message either way, so attackers can't tell which emails exist.
            throw new InvalidCredentialsException("Invalid email or password");
        }
        return tokenService.issue(user.get());
    }

    private String newAccountNumber() {
        String number;
        do {
            number = "SP" + String.format("%010d", RANDOM.nextLong(10_000_000_000L));
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }
}
