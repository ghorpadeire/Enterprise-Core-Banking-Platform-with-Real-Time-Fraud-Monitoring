package com.banking.platform.transaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByTransactionId(Long transactionId);

    boolean existsByTransactionIdAndEntryType(Long transactionId, LedgerEntryType entryType);
}
