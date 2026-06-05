package com.banking.platform.transaction;

import java.math.BigDecimal;

public record MoneyMovementCommand(Long accountId, BigDecimal amount, String referenceId) {
}
