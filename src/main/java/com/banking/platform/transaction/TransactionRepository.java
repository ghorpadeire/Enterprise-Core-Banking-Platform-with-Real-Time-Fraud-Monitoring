package com.banking.platform.transaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;

public interface TransactionRepository extends JpaRepository<BankingTransaction, Long> {

    Page<BankingTransaction> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);

    long countByAccountCustomerIdAndTypeAndStatusAndCreatedAtGreaterThanEqual(Long customerId, TransactionType type, TransactionStatus status, OffsetDateTime since);

    default long countRecentTransfersByCustomer(Long customerId, OffsetDateTime since) {
        return countByAccountCustomerIdAndTypeAndStatusAndCreatedAtGreaterThanEqual(customerId, TransactionType.TRANSFER, TransactionStatus.POSTED, since);
    }
}
