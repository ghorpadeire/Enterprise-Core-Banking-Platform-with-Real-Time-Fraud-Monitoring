package com.banking.platform.account.dto;

import com.banking.platform.account.AccountStatus;
import com.banking.platform.account.AccountType;

import java.math.BigDecimal;

public record AccountResponse(Long id, Long customerId, String accountNumber, AccountType accountType, AccountStatus status,
                              BigDecimal availableBalance, BigDecimal ledgerBalance, BigDecimal dailyTransferLimit) {
}
