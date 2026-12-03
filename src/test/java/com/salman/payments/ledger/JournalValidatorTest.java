package com.salman.payments.ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.salman.payments.exception.LedgerException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class JournalValidatorTest {

    private static BigDecimal usd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void balancedJournalIsAccepted() {
        JournalValidator.validate(List.of(Posting.debit(1L, usd("50.00")), Posting.credit(2L, usd("50.00"))));
    }

    @Test
    void splitJournalThatBalancesIsAccepted() {
        JournalValidator.validate(List.of(Posting.debit(1L, usd("100.00")),
                Posting.credit(2L, usd("97.50")), Posting.credit(3L, usd("2.50"))));
    }

    @Test
    void unbalancedJournalIsRejected() {
        assertThrows(LedgerException.class, () -> JournalValidator.validate(
                List.of(Posting.debit(1L, usd("50.00")), Posting.credit(2L, usd("49.99")))));
    }

    @Test
    void singleLineJournalIsRejected() {
        assertThrows(LedgerException.class, () -> JournalValidator.validate(List.of(Posting.debit(1L, usd("50.00")))));
    }

    @Test
    void zeroNegativeAndFractionalCentAmountsAreRejected() {
        assertThrows(LedgerException.class, () -> JournalValidator.validate(
                List.of(Posting.debit(1L, BigDecimal.ZERO), Posting.credit(2L, BigDecimal.ZERO))));
        assertThrows(LedgerException.class, () -> JournalValidator.validate(
                List.of(Posting.debit(1L, usd("-5")), Posting.credit(2L, usd("-5")))));
        assertThrows(LedgerException.class, () -> JournalValidator.validate(
                List.of(Posting.debit(1L, usd("1.005")), Posting.credit(2L, usd("1.005")))));
    }

    @Test
    void creditsAddAndDebitsSubtract() {
        assertEquals(usd("10.00"), Posting.credit(1L, usd("10.00")).balanceDelta());
        assertEquals(usd("-10.00"), Posting.debit(1L, usd("10.00")).balanceDelta());
    }

    @Test
    void requestHashDistinguishesFieldBoundaries() {
        assertEquals(RequestHasher.hash("TRANSFER", "SP1", "10.00"), RequestHasher.hash("TRANSFER", "SP1", "10.00"));
        assertNotEquals(RequestHasher.hash("ab", "c"), RequestHasher.hash("a", "bc"));
        assertNotEquals(RequestHasher.hash("TRANSFER", "SP1", "10.00"), RequestHasher.hash("TRANSFER", "SP1", "10.01"));
    }
}
