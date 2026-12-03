package com.salman.payments.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * consistent = every cached balance matches the ledger, every journal balances, and all
 * balances sum to zero.
 */
public record ReconciliationReport(
        boolean consistent,
        int accountsChecked,
        List<String> balanceMismatches,
        List<UUID> unbalancedJournals,
        BigDecimal sumOfAllBalances,
        BigDecimal totalVolume) {
}
