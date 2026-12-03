package com.salman.payments.model;

/** User wallets, plus system accounts representing money entering and leaving the platform. */
public enum AccountType {
    USER_WALLET,
    EXTERNAL_FUNDING,
    EXTERNAL_PAYOUTS
}
