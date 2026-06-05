package com.banking.platform.transaction.event;

import com.banking.platform.transaction.TransactionStatus;
import com.banking.platform.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record TransactionCreatedEvent(
        Long transactionId,
        Long accountId,
        Long customerId,
        TransactionType type,
        BigDecimal amount,
        TransactionStatus status,
        String referenceId,
        OffsetDateTime createdAt
) {
}
