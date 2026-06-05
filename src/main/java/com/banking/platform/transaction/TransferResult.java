package com.banking.platform.transaction;

import java.math.BigDecimal;

public record TransferResult(
        Long transferId,
        Long fromAccountId,
        Long toAccountId,
        Long withdrawalTransactionId,
        Long depositTransactionId,
        BigDecimal amount,
        TransferStatus status,
        String idempotencyKey
) {
}
