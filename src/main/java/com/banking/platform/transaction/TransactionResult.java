package com.banking.platform.transaction;

import java.math.BigDecimal;

public record TransactionResult(
        Long transactionId,
        Long accountId,
        TransactionType type,
        TransactionStatus status,
        BigDecimal amount,
        String referenceId
) {
}
