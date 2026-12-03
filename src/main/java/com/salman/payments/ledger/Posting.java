package com.salman.payments.ledger;

import com.salman.payments.model.Direction;
import java.math.BigDecimal;

/**
 * A requested debit or credit. It holds only the account ID, not the account entity, so
 * balances are always read after the row lock is taken, never from a stale earlier read.
 */
public record Posting(Long accountId, Direction direction, BigDecimal amount) {

    public static Posting debit(Long accountId, BigDecimal amount) {
        return new Posting(accountId, Direction.DEBIT, amount);
    }

    public static Posting credit(Long accountId, BigDecimal amount) {
        return new Posting(accountId, Direction.CREDIT, amount);
    }

    /** Effect on the account balance: credits add, debits subtract. */
    public BigDecimal balanceDelta() {
        return direction == Direction.CREDIT ? amount : amount.negate();
    }
}
