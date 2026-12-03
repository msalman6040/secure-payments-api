package com.salman.payments.service;

import com.salman.payments.dto.ProfileResponse;
import com.salman.payments.dto.StatementLine;
import com.salman.payments.exception.NotFoundException;
import com.salman.payments.model.Account;
import com.salman.payments.model.AccountType;
import com.salman.payments.model.AppUser;
import com.salman.payments.repository.AccountRepository;
import com.salman.payments.repository.AppUserRepository;
import com.salman.payments.repository.LedgerLineRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AppUserRepository userRepository;
    private final AccountRepository accountRepository;
    private final LedgerLineRepository lineRepository;

    public AccountService(AppUserRepository userRepository, AccountRepository accountRepository,
                          LedgerLineRepository lineRepository) {
        this.userRepository = userRepository;
        this.accountRepository = accountRepository;
        this.lineRepository = lineRepository;
    }

    @Transactional(readOnly = true)
    public ProfileResponse profile(Long userId) {
        AppUser user = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
        Account wallet = wallet(userId);
        return new ProfileResponse(user.getEmail(), user.getFullName(), user.getRole(), wallet.getAccountNumber(),
                wallet.getCurrency(), wallet.getBalance());
    }

    /** The user's own wallet history only; there's no way to request another user's statement. */
    @Transactional(readOnly = true)
    public List<StatementLine> statement(Long userId) {
        return lineRepository.statement(wallet(userId).getId()).stream()
                .map(l -> new StatementLine(l.getJournal().getId(), l.getJournal().getType(), l.getDirection(),
                        l.getAmount(), l.getBalanceAfter(), l.getJournal().getDescription(), l.getJournal().getCreatedAt()))
                .toList();
    }

    private Account wallet(Long userId) {
        return accountRepository.findFirstByOwnerIdAndType(userId, AccountType.USER_WALLET)
                .orElseThrow(() -> new NotFoundException("Wallet not found"));
    }
}
