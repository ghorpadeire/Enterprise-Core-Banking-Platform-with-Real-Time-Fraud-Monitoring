package com.banking.platform.fraud.event;

import com.banking.platform.fraud.FraudRuleCode;
import com.banking.platform.fraud.FraudSeverity;

import java.time.OffsetDateTime;

public record FraudAlertCreatedEvent(
        Long alertId,
        Long transactionId,
        Long accountId,
        Long customerId,
        FraudRuleCode ruleCode,
        FraudSeverity severity,
        OffsetDateTime createdAt
) {
}
