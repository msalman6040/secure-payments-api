package com.salman.payments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.salman.payments.exception.InvalidRequestException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PaymentAmountTest {

    @Test
    void amountsAreNormalizedToCents() {
        assertEquals(new BigDecimal("12.50"), PaymentService.money(new BigDecimal("12.5")));
        assertEquals(new BigDecimal("25000.00"), PaymentService.money(new BigDecimal("25000")));
    }

    @Test
    void invalidAmountsAreRejected() {
        assertThrows(InvalidRequestException.class, () -> PaymentService.money(null));
        assertThrows(InvalidRequestException.class, () -> PaymentService.money(BigDecimal.ZERO));
        assertThrows(InvalidRequestException.class, () -> PaymentService.money(new BigDecimal("0.001")));
        assertThrows(InvalidRequestException.class, () -> PaymentService.money(new BigDecimal("25000.01")));
    }
}
