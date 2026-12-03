package com.salman.payments.controller;

import com.salman.payments.dto.AmountRequest;
import com.salman.payments.dto.PaymentResponse;
import com.salman.payments.dto.ProfileResponse;
import com.salman.payments.dto.StatementLine;
import com.salman.payments.dto.TransferRequest;
import com.salman.payments.exception.InvalidRequestException;
import com.salman.payments.service.AccountService;
import com.salman.payments.service.PaymentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the signed-in user. The user ID always comes from the verified token,
 * never from the request, so users can only act on their own wallet.
 */
@RestController
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class WalletController {

    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{8,64}");

    private final AccountService accountService;
    private final PaymentService paymentService;

    public WalletController(AccountService accountService, PaymentService paymentService) {
        this.accountService = accountService;
        this.paymentService = paymentService;
    }

    @GetMapping("/me")
    public ProfileResponse me(@AuthenticationPrincipal Jwt jwt) {
        return accountService.profile(userId(jwt));
    }

    @GetMapping("/wallet/transactions")
    public List<StatementLine> transactions(@AuthenticationPrincipal Jwt jwt) {
        return accountService.statement(userId(jwt));
    }

    @PostMapping("/payments/deposit")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse deposit(@AuthenticationPrincipal Jwt jwt,
                                   @RequestHeader("Idempotency-Key") String key,
                                   @Valid @RequestBody AmountRequest request) {
        return paymentService.deposit(userId(jwt), checkKey(key), request);
    }

    @PostMapping("/payments/transfer")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse transfer(@AuthenticationPrincipal Jwt jwt,
                                    @RequestHeader("Idempotency-Key") String key,
                                    @Valid @RequestBody TransferRequest request) {
        return paymentService.transfer(userId(jwt), checkKey(key), request);
    }

    @PostMapping("/payments/withdraw")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse withdraw(@AuthenticationPrincipal Jwt jwt,
                                    @RequestHeader("Idempotency-Key") String key,
                                    @Valid @RequestBody AmountRequest request) {
        return paymentService.withdraw(userId(jwt), checkKey(key), request);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    private static String checkKey(String key) {
        if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
            throw new InvalidRequestException("Idempotency-Key header must be 8-64 letters, digits, '-' or '_' (a UUID works)");
        }
        return key;
    }
}
