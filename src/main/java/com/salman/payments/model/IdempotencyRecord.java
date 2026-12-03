package com.salman.payments.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Remembers each (user, Idempotency-Key) pair, so a retried request (for example after a
 * network timeout) returns the original result instead of moving money twice.
 */
@Entity
@Table(name = "idempotency_records",
        uniqueConstraints = @UniqueConstraint(columnNames = {"userId", "idempotencyKey"}))
public class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 64)
    private String idempotencyKey;

    /** SHA-256 of the request, to detect the same key being reused for a different request. */
    @Column(nullable = false, length = 64)
    private String requestHash;

    @Column(nullable = false)
    private UUID journalId;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected IdempotencyRecord() {
        // required by JPA
    }

    public IdempotencyRecord(Long userId, String idempotencyKey, String requestHash, UUID journalId) {
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.journalId = journalId;
    }

    public String getRequestHash() { return requestHash; }
    public UUID getJournalId() { return journalId; }
}
