package com.salman.payments.dto;

import com.salman.payments.model.JournalType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** replayed = true when this is the stored result of an earlier request with the same Idempotency-Key. */
public record PaymentResponse(
        UUID transactionId,
        JournalType type,
        BigDecimal amount,
        String counterpartyAccount,
        BigDecimal walletBalanceAfter,
        Instant createdAt,
        boolean replayed) {
}
