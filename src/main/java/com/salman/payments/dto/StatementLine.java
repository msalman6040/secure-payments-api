package com.salman.payments.dto;

import com.salman.payments.model.Direction;
import com.salman.payments.model.JournalType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StatementLine(UUID transactionId, JournalType type, Direction direction, BigDecimal amount,
                            BigDecimal balanceAfter, String description, Instant createdAt) {
}
