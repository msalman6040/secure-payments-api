package com.salman.payments.repository;

import com.salman.payments.model.Account;
import com.salman.payments.model.AccountType;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    Optional<Account> findFirstByOwnerIdAndType(Long ownerId, AccountType type);

    Optional<Account> findFirstByType(AccountType type);

    // ID-only lookups: payments never load account entities before the ledger locks them.
    @Query("select a.id from Account a where a.owner.id = :ownerId and a.type = com.salman.payments.model.AccountType.USER_WALLET")
    Optional<Long> findWalletId(@Param("ownerId") Long ownerId);

    @Query("select a.id from Account a where a.accountNumber = :number and a.type = com.salman.payments.model.AccountType.USER_WALLET")
    Optional<Long> findWalletIdByNumber(@Param("number") String accountNumber);

    @Query("select a.id from Account a where a.type = :type")
    Optional<Long> findSystemAccountId(@Param("type") AccountType type);

    boolean existsByAccountNumber(String accountNumber);

    /**
     * SELECT ... FOR UPDATE on every account in a journal, always in ID order. Locking in a
     * consistent order means two opposite transfers (A to B and B to A) can't deadlock.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id in :ids order by a.id")
    List<Account> lockAllByIdOrdered(@Param("ids") Collection<Long> ids);
}
