package com.salman.payments.repository;

import com.salman.payments.model.LedgerLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerLineRepository extends JpaRepository<LedgerLine, Long> {

    @Query("select l from LedgerLine l join fetch l.journal where l.account.id = :accountId order by l.id desc")
    List<LedgerLine> statement(@Param("accountId") Long accountId);

    List<LedgerLine> findByJournalId(UUID journalId);

    /** Ledger balance per account: sum of credits minus sum of debits. */
    @Query("""
            select l.account.id,
                   coalesce(sum(case when l.direction = com.salman.payments.model.Direction.CREDIT then l.amount else 0 end), 0)
                 - coalesce(sum(case when l.direction = com.salman.payments.model.Direction.DEBIT then l.amount else 0 end), 0)
            from LedgerLine l group by l.account.id
            """)
    List<Object[]> ledgerBalances();

    /** Journals whose debits don't equal their credits (should always be empty). */
    @Query("""
            select l.journal.id from LedgerLine l group by l.journal.id
            having sum(case when l.direction = com.salman.payments.model.Direction.DEBIT then l.amount else 0 end)
                <> sum(case when l.direction = com.salman.payments.model.Direction.CREDIT then l.amount else 0 end)
            """)
    List<UUID> unbalancedJournals();

    @Query("select coalesce(sum(l.amount), 0) from LedgerLine l where l.direction = com.salman.payments.model.Direction.DEBIT")
    BigDecimal totalDebits();
}
