package com.salman.payments.service;

import com.salman.payments.dto.AmountRequest;
import com.salman.payments.dto.PaymentResponse;
import com.salman.payments.dto.TransferRequest;
import com.salman.payments.exception.IdempotencyConflictException;
import com.salman.payments.exception.InvalidRequestException;
import com.salman.payments.exception.NotFoundException;
import com.salman.payments.ledger.LedgerService;
import com.salman.payments.ledger.Posting;
import com.salman.payments.ledger.RequestHasher;
import com.salman.payments.model.AccountType;
import com.salman.payments.model.IdempotencyRecord;
import com.salman.payments.model.JournalEntry;
import com.salman.payments.model.JournalType;
import com.salman.payments.model.LedgerLine;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.IdempotencyRecordRepository;
import com.salman.payments.repository.JournalEntryRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deposits, transfers and withdrawals. Each runs in one database transaction: the ledger
 * journal and the idempotency record are committed together or not at all.
 */
@Service
public class PaymentService {

    /** Largest single payment allowed. */
    public static final BigDecimal MAX_PAYMENT = new BigDecimal("25000.00");

    private final LedgerService ledgerService;
    private final AccountRepository accountRepository;
    private final JournalEntryRepository journalRepository;
    private final IdempotencyRecordRepository idempotencyRepository;

    public PaymentService(LedgerService ledgerService, AccountRepository accountRepository,
                          JournalEntryRepository journalRepository, IdempotencyRecordRepository idempotencyRepository) {
        this.ledgerService = ledgerService;
        this.accountRepository = accountRepository;
        this.journalRepository = journalRepository;
        this.idempotencyRepository = idempotencyRepository;
    }

    /** Simulates funding the wallet from a card or bank: money enters from the external funding account. */
    @Transactional
    public PaymentResponse deposit(Long userId, String idempotencyKey, AmountRequest req) {
        BigDecimal amount = money(req.amount());
        String hash = RequestHasher.hash("DEPOSIT", amount.toPlainString(), clean(req.description()));
        Optional<PaymentResponse> replay = replay(userId, idempotencyKey, hash);
        if (replay.isPresent()) {
            return replay.get();
        }
        Long wallet = walletId(userId);
        Long funding = systemAccount(AccountType.EXTERNAL_FUNDING);
        JournalEntry journal = ledgerService.post(JournalType.DEPOSIT, describe(req.description(), "Deposit"), userId,
                List.of(Posting.debit(funding, amount), Posting.credit(wallet, amount)));
        return record(userId, idempotencyKey, hash, journal);
    }

    @Transactional
    public PaymentResponse transfer(Long userId, String idempotencyKey, TransferRequest req) {
        BigDecimal amount = money(req.amount());
        String to = req.toAccountNumber().trim().toUpperCase();
        String hash = RequestHasher.hash("TRANSFER", to, amount.toPlainString(), clean(req.description()));
        Optional<PaymentResponse> replay = replay(userId, idempotencyKey, hash);
        if (replay.isPresent()) {
            return replay.get();
        }
        Long from = walletId(userId);
        Long recipient = accountRepository.findWalletIdByNumber(to)
                .orElseThrow(() -> new NotFoundException("No wallet with account number " + to));
        if (recipient.equals(from)) {
            throw new InvalidRequestException("You can't transfer to your own wallet");
        }
        JournalEntry journal = ledgerService.post(JournalType.TRANSFER, describe(req.description(), "Transfer to " + to),
                userId, List.of(Posting.debit(from, amount), Posting.credit(recipient, amount)));
        return record(userId, idempotencyKey, hash, journal);
    }

    /** Simulates paying out to the user's bank: money leaves through the external payouts account. */
    @Transactional
    public PaymentResponse withdraw(Long userId, String idempotencyKey, AmountRequest req) {
        BigDecimal amount = money(req.amount());
        String hash = RequestHasher.hash("WITHDRAWAL", amount.toPlainString(), clean(req.description()));
        Optional<PaymentResponse> replay = replay(userId, idempotencyKey, hash);
        if (replay.isPresent()) {
            return replay.get();
        }
        Long wallet = walletId(userId);
        Long payouts = systemAccount(AccountType.EXTERNAL_PAYOUTS);
        JournalEntry journal = ledgerService.post(JournalType.WITHDRAWAL, describe(req.description(), "Withdrawal"),
                userId, List.of(Posting.debit(wallet, amount), Posting.credit(payouts, amount)));
        return record(userId, idempotencyKey, hash, journal);
    }

    private Optional<PaymentResponse> replay(Long userId, String key, String hash) {
        return idempotencyRepository.findByUserIdAndIdempotencyKey(userId, key).map(existing -> {
            if (!existing.getRequestHash().equals(hash)) {
                throw new IdempotencyConflictException(
                        "This Idempotency-Key was already used for a different request. Use a new key for a new payment.");
            }
            JournalEntry journal = journalRepository.findById(existing.getJournalId())
                    .orElseThrow(() -> new IllegalStateException("Idempotency record points to a missing journal"));
            return toResponse(journal, userId, true);
        });
    }

    private PaymentResponse record(Long userId, String key, String hash, JournalEntry journal) {
        idempotencyRepository.save(new IdempotencyRecord(userId, key, hash, journal.getId()));
        return toResponse(journal, userId, false);
    }

    private PaymentResponse toResponse(JournalEntry journal, Long userId, boolean replayed) {
        Long wallet = walletId(userId);
        LedgerLine mine = null;
        LedgerLine theirs = null;
        for (LedgerLine line : journal.getLines()) {
            if (line.getAccount().getId().equals(wallet)) {
                mine = line;
            } else {
                theirs = line;
            }
        }
        if (mine == null || theirs == null) {
            throw new IllegalStateException("Journal " + journal.getId() + " doesn't involve the user's wallet");
        }
        String counterparty = theirs.getAccount().isSystemAccount() ? null : theirs.getAccount().getAccountNumber();
        return new PaymentResponse(journal.getId(), journal.getType(), mine.getAmount(), counterparty,
                mine.getBalanceAfter(), journal.getCreatedAt(), replayed);
    }

    private Long walletId(Long userId) {
        return accountRepository.findWalletId(userId).orElseThrow(() -> new NotFoundException("Wallet not found"));
    }

    private Long systemAccount(AccountType type) {
        return accountRepository.findSystemAccountId(type)
                .orElseThrow(() -> new IllegalStateException("System account " + type + " is missing"));
    }

    static BigDecimal money(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidRequestException("Amount must be greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidRequestException("Amount can have at most 2 decimal places");
        }
        BigDecimal normalized = amount.setScale(2);
        if (normalized.compareTo(MAX_PAYMENT) > 0) {
            throw new InvalidRequestException("The maximum single payment is " + MAX_PAYMENT);
        }
        return normalized;
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }

    private static String describe(String description, String fallback) {
        String d = clean(description);
        return d.isEmpty() ? fallback : d;
    }
}
