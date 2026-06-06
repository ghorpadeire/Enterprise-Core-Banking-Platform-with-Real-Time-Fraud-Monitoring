package com.banking.platform.transaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.math.BigDecimal;

public interface TransactionRepository extends JpaRepository<BankingTransaction, Long> {

    Page<BankingTransaction> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);

    @Query("""
            select count(distinct t.id)
            from BankingTransaction t
            join LedgerEntry l on l.transaction = t
            where t.account.customer.id = :customerId
              and t.type = com.banking.platform.transaction.TransactionType.TRANSFER
              and t.status = com.banking.platform.transaction.TransactionStatus.POSTED
              and l.entryType = com.banking.platform.transaction.LedgerEntryType.DEBIT
              and t.createdAt >= :since
              and t.createdAt <= :until
            """)
    long countRecentTransfersByCustomer(@Param("customerId") Long customerId,
                                        @Param("since") OffsetDateTime since,
                                        @Param("until") OffsetDateTime until);

    @Query("""
            select coalesce(sum(t.amount), 0)
            from BankingTransaction t
            join LedgerEntry l on l.transaction = t
            where t.account.id = :accountId
              and t.type = com.banking.platform.transaction.TransactionType.TRANSFER
              and t.status = com.banking.platform.transaction.TransactionStatus.POSTED
              and l.entryType = com.banking.platform.transaction.LedgerEntryType.DEBIT
              and t.createdAt >= :since
              and t.createdAt < :until
            """)
    BigDecimal sumOutgoingTransfers(@Param("accountId") Long accountId,
                                    @Param("since") OffsetDateTime since,
                                    @Param("until") OffsetDateTime until);
}
