package com.banking.platform.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<BankingTransaction, Long> {
}
