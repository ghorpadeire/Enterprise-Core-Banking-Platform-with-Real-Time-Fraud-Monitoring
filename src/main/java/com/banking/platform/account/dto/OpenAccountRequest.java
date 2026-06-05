package com.banking.platform.account.dto;

import com.banking.platform.account.AccountType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record OpenAccountRequest(
        @NotNull Long customerId,
        String accountNumber,
        @NotNull AccountType accountType,
        @Positive BigDecimal dailyTransferLimit
) {
}
