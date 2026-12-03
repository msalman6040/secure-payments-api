package com.salman.payments.service;

import com.salman.payments.dto.ReconciliationReport;
import com.salman.payments.model.Account;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.LedgerLineRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Proves the books are right: recomputes every balance from the ledger and compares it to
 * the cached balance, checks every journal balances, and checks all balances sum to zero.
 */
@Service
public class ReconciliationService {

    private final AccountRepository accountRepository;
    private final LedgerLineRepository lineRepository;

    public ReconciliationService(AccountRepository accountRepository, LedgerLineRepository lineRepository) {
        this.accountRepository = accountRepository;
        this.lineRepository = lineRepository;
    }

    @Transactional(readOnly = true)
    public ReconciliationReport reconcile() {
        Map<Long, BigDecimal> ledger = new HashMap<>();
        for (Object[] row : lineRepository.ledgerBalances()) {
            ledger.put((Long) row[0], new BigDecimal(row[1].toString()));
        }
        List<String> mismatches = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        List<Account> accounts = accountRepository.findAll();
        for (Account a : accounts) {
            BigDecimal fromLedger = ledger.getOrDefault(a.getId(), BigDecimal.ZERO);
            if (fromLedger.compareTo(a.getBalance()) != 0) {
                mismatches.add(a.getAccountNumber() + ": cached " + a.getBalance() + ", ledger " + fromLedger);
            }
            sum = sum.add(a.getBalance());
        }
        List<UUID> unbalanced = lineRepository.unbalancedJournals();
        boolean consistent = mismatches.isEmpty() && unbalanced.isEmpty() && sum.signum() == 0;
        return new ReconciliationReport(consistent, accounts.size(), mismatches, unbalanced, sum,
                lineRepository.totalDebits());
    }
}
