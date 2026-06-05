package com.banking.platform.transaction.dto;

import com.banking.platform.transaction.TransactionStatus;
import com.banking.platform.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record TransactionResponse(Long id, Long accountId, TransactionType type, BigDecimal amount, TransactionStatus status,
                                  String referenceId, OffsetDateTime createdAt) {
}
