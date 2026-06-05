package com.banking.platform.transaction;

import java.math.BigDecimal;

public record TransferCommand(
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        String referenceId,
        String idempotencyKey
) {
}
