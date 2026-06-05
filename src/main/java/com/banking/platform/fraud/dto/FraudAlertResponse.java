package com.banking.platform.fraud.dto;

import com.banking.platform.fraud.FraudAlertStatus;
import com.banking.platform.fraud.FraudRuleCode;
import com.banking.platform.fraud.FraudSeverity;

import java.time.OffsetDateTime;

public record FraudAlertResponse(Long id, Long transactionId, Long accountId, Long customerId, FraudRuleCode ruleCode,
                                 FraudSeverity severity, FraudAlertStatus status, String assignedTo, String notes,
                                 OffsetDateTime createdAt, OffsetDateTime resolvedAt) {
}
