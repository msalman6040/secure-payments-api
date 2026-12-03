package com.salman.payments.ledger;

import com.salman.payments.exception.LedgerException;
import com.salman.payments.model.Direction;
import java.math.BigDecimal;
import java.util.List;

/** The rules every journal must follow before anything is written. */
public final class JournalValidator {

    private JournalValidator() {
    }

    public static void validate(List<Posting> postings) {
        if (postings == null || postings.size() < 2) {
            throw new LedgerException("A journal needs at least one debit and one credit");
        }
        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;
        for (Posting p : postings) {
            if (p.amount() == null || p.amount().signum() <= 0) {
                throw new LedgerException("Ledger amounts must be positive");
            }
            if (p.amount().stripTrailingZeros().scale() > 2) {
                throw new LedgerException("Ledger amounts can have at most 2 decimal places");
            }
            if (p.direction() == Direction.DEBIT) {
                debits = debits.add(p.amount());
            } else {
                credits = credits.add(p.amount());
            }
        }
        // The core double-entry rule: money is never created or destroyed, only moved.
        if (debits.compareTo(credits) != 0) {
            throw new LedgerException("Unbalanced journal: debits " + debits + " != credits " + credits);
        }
    }
}
