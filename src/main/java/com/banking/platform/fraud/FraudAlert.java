package com.banking.platform.fraud;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

@Entity
@Table(name = "fraud_alerts")
public class FraudAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_code", nullable = false)
    private FraudRuleCode ruleCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FraudSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FraudAlertStatus status;

    @Column(name = "assigned_to")
    private String assignedTo;

    @Column
    private String notes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    protected FraudAlert() {
    }

    public FraudAlert(Long transactionId, Long accountId, Long customerId, FraudRuleCode ruleCode, FraudSeverity severity, String notes) {
        this.transactionId = transactionId;
        this.accountId = accountId;
        this.customerId = customerId;
        this.ruleCode = ruleCode;
        this.severity = severity;
        this.status = FraudAlertStatus.OPEN;
        this.notes = notes;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public FraudRuleCode getRuleCode() {
        return ruleCode;
    }

    public FraudSeverity getSeverity() {
        return severity;
    }

    public FraudAlertStatus getStatus() {
        return status;
    }

    public String getAssignedTo() {
        return assignedTo;
    }

    public String getNotes() {
        return notes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void resolve(String analyst, String notes) {
        this.status = FraudAlertStatus.RESOLVED;
        this.assignedTo = analyst;
        this.notes = notes;
        this.resolvedAt = OffsetDateTime.now();
    }
}
