package com.banking.platform.transaction.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record MoneyMovementRequest(@NotNull Long accountId, @NotNull @Positive BigDecimal amount, String referenceId) {
}
