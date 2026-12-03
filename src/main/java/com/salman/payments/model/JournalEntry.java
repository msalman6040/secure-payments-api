package com.salman.payments.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One business event (a deposit, transfer or withdrawal) made of balanced ledger lines. Immutable once written. */
@Entity
@Table(name = "journal_entries")
public class JournalEntry {

    @Id
    private UUID id = UUID.randomUUID();

    // Null until first saved, which tells Spring Data this entity is new (the UUID is assigned up front).
    @Version
    private Long version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JournalType type;

    @Column(length = 140)
    private String description;

    @Column(nullable = false)
    private Long initiatedByUserId;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "journal", cascade = CascadeType.PERSIST)
    private List<LedgerLine> lines = new ArrayList<>();

    protected JournalEntry() {
        // required by JPA
    }

    public JournalEntry(JournalType type, String description, Long initiatedByUserId) {
        this.type = type;
        this.description = description;
        this.initiatedByUserId = initiatedByUserId;
    }

    public void addLine(LedgerLine line) {
        lines.add(line);
    }

    public UUID getId() { return id; }
    public JournalType getType() { return type; }
    public String getDescription() { return description; }
    public Long getInitiatedByUserId() { return initiatedByUserId; }
    public Instant getCreatedAt() { return createdAt; }
    public List<LedgerLine> getLines() { return lines; }
}
