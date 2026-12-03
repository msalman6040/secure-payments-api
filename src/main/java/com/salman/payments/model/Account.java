package com.salman.payments.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * A ledger account. User wallets can never go below zero. The two system accounts
 * (external funding and payouts) stand for money entering and leaving the platform,
 * so across all accounts, balances always sum to exactly zero.
 */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 12)
    private String accountNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private AppUser owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountType type;

    @Column(nullable = false, length = 3)
    private String currency = "USD";

    /** Cached balance (credits - debits), kept in step with the ledger and checked by reconciliation. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO.setScale(2);

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Account() {
        // required by JPA
    }

    public Account(String accountNumber, AppUser owner, AccountType type) {
        this.accountNumber = accountNumber;
        this.owner = owner;
        this.type = type;
    }

    /** Test helper: IDs normally come from the database. */
    public Account withId(Long id) {
        this.id = id;
        return this;
    }

    public boolean isSystemAccount() {
        return type != AccountType.USER_WALLET;
    }

    public void applyBalanceChange(BigDecimal delta) {
        balance = balance.add(delta);
    }

    public Long getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public AppUser getOwner() { return owner; }
    public AccountType getType() { return type; }
    public String getCurrency() { return currency; }
    public BigDecimal getBalance() { return balance; }
    public Instant getCreatedAt() { return createdAt; }
}
