package com.banking.platform.fraud;

import com.banking.platform.audit.AuditService;
import com.banking.platform.transaction.LedgerEntryRepository;
import com.banking.platform.transaction.LedgerEntryType;
import com.banking.platform.transaction.TransactionRepository;
import com.banking.platform.transaction.TransactionStatus;
import com.banking.platform.transaction.TransactionType;
import com.banking.platform.transaction.event.TransactionCreatedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Service
public class FraudRuleService {

    private final FraudAlertRepository fraudAlertRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final FraudAlertEventPublisher eventPublisher;
    private final AuditService auditService;
    private final BigDecimal largeTransactionThreshold;

    public FraudRuleService(FraudAlertRepository fraudAlertRepository,
                            TransactionRepository transactionRepository,
                            LedgerEntryRepository ledgerEntryRepository,
                            FraudAlertEventPublisher eventPublisher,
                            AuditService auditService,
                            @Value("${banking.fraud.large-transaction-threshold}") BigDecimal largeTransactionThreshold) {
        this.fraudAlertRepository = fraudAlertRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.eventPublisher = eventPublisher;
        this.auditService = auditService;
        // TODO move fraud thresholds and velocity windows into audited analyst-managed configuration.
        this.largeTransactionThreshold = largeTransactionThreshold;
    }

    @Transactional
    public void evaluate(TransactionCreatedEvent event) {
        if (event.status() != TransactionStatus.POSTED) {
            return;
        }
        if (event.amount().compareTo(largeTransactionThreshold) > 0) {
            createAlert(event, FraudRuleCode.LARGE_TRANSACTION, FraudSeverity.CRITICAL, "Transaction exceeds configured large transaction threshold");
        }
        if (event.type() == TransactionType.TRANSFER && ledgerEntryRepository.existsByTransactionIdAndEntryType(event.transactionId(), LedgerEntryType.DEBIT)) {
            OffsetDateTime since = event.createdAt().minusMinutes(10);
            long recentTransfers = transactionRepository.countRecentTransfersByCustomer(event.customerId(), since, event.createdAt());
            if (recentTransfers > 5) {
                createAlert(event, FraudRuleCode.HIGH_VELOCITY, FraudSeverity.HIGH, "More than five transfers in ten minutes for the same customer");
            }
        }
    }

    private void createAlert(TransactionCreatedEvent event, FraudRuleCode ruleCode, FraudSeverity severity, String notes) {
        if (fraudAlertRepository.existsByTransactionIdAndRuleCode(event.transactionId(), ruleCode)) {
            return;
        }
        FraudAlert alert = fraudAlertRepository.save(new FraudAlert(
                event.transactionId(),
                event.accountId(),
                event.customerId(),
                ruleCode,
                severity,
                notes
        ));
        auditService.log("FRAUD_ALERT_CREATED", "FRAUD_ALERT", alert.getId(), "Rule " + ruleCode + " severity " + severity);
        eventPublisher.alertCreated(alert);
    }
}
