package com.banking.platform.transaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<BankingTransaction, Long> {

    Page<BankingTransaction> findByAccountIdOrderByCreatedAtDesc(Long accountId, Pageable pageable);
}
