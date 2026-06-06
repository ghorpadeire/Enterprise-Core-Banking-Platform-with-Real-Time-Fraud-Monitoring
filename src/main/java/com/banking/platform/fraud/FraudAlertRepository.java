package com.banking.platform.fraud;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long> {

    Page<FraudAlert> findAllByOrderByCreatedAtDesc(Pageable pageable);

    boolean existsByTransactionIdAndRuleCode(Long transactionId, FraudRuleCode ruleCode);
}
