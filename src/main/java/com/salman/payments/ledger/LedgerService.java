package com.salman.payments.ledger;

import com.salman.payments.exception.InsufficientFundsException;
import com.salman.payments.exception.LedgerException;
import com.salman.payments.model.Account;
import com.salman.payments.model.JournalEntry;
import com.salman.payments.model.JournalType;
import com.salman.payments.model.LedgerLine;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.JournalEntryRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The only code allowed to change balances. Every change is a balanced, append-only journal. */
@Service
public class LedgerService {

    private final AccountRepository accountRepository;
    private final JournalEntryRepository journalRepository;

    public LedgerService(AccountRepository accountRepository, JournalEntryRepository journalRepository) {
        this.accountRepository = accountRepository;
        this.journalRepository = journalRepository;
    }

    /** Must join the caller's transaction, so the journal and the idempotency record commit together. */
    @Transactional(propagation = Propagation.MANDATORY)
    public JournalEntry post(JournalType type, String description, Long userId, List<Posting> postings) {
        JournalValidator.validate(postings);

        // SELECT ... FOR UPDATE on every affected account, in ID order, before any balance is read.
        TreeSet<Long> ids = postings.stream().map(Posting::accountId).collect(Collectors.toCollection(TreeSet::new));
        Map<Long, Account> locked = accountRepository.lockAllByIdOrdered(ids).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        if (locked.size() != ids.size()) {
            throw new LedgerException("Unknown account in journal");
        }
        if (locked.values().stream().map(Account::getCurrency).distinct().count() > 1) {
            throw new LedgerException("All lines in a journal must use the same currency");
        }

        JournalEntry journal = new JournalEntry(type, description, userId);
        for (Posting p : postings) {
            Account account = locked.get(p.accountId());
            account.applyBalanceChange(p.balanceDelta());
            journal.addLine(new LedgerLine(journal, account, p.direction(), p.amount().setScale(2), account.getBalance()));
        }
        for (Account account : locked.values()) {
            if (!account.isSystemAccount() && account.getBalance().signum() < 0) {
                BigDecimal available = account.getBalance().subtract(netChange(account.getId(), postings));
                // Throwing rolls back the whole transaction, including the balance changes above.
                throw new InsufficientFundsException("Insufficient funds: available balance is " + available);
            }
        }
        return journalRepository.save(journal);
    }

    private static BigDecimal netChange(Long accountId, List<Posting> postings) {
        return postings.stream()
                .filter(p -> p.accountId().equals(accountId))
                .map(Posting::balanceDelta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
