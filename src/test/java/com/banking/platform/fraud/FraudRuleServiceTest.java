package com.banking.platform.fraud;

import com.banking.platform.audit.AuditService;
import com.banking.platform.transaction.LedgerEntryRepository;
import com.banking.platform.transaction.LedgerEntryType;
import com.banking.platform.transaction.TransactionRepository;
import com.banking.platform.transaction.TransactionStatus;
import com.banking.platform.transaction.TransactionType;
import com.banking.platform.transaction.event.TransactionCreatedEvent;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FraudRuleServiceTest {

    FraudAlertRepository fraudAlertRepository = mock(FraudAlertRepository.class);
    TransactionRepository transactionRepository = mock(TransactionRepository.class);
    LedgerEntryRepository ledgerEntryRepository = mock(LedgerEntryRepository.class);
    FraudAlertEventPublisher eventPublisher = mock(FraudAlertEventPublisher.class);
    AuditService auditService = mock(AuditService.class);
    FraudRuleService fraudRuleService = new FraudRuleService(fraudAlertRepository, transactionRepository, ledgerEntryRepository, eventPublisher, auditService, new BigDecimal("10000.00"));

    @Test
    void largeTransactionCreatesCriticalAlert() {
        TransactionCreatedEvent event = event(TransactionType.DEPOSIT, new BigDecimal("10000.01"));
        when(fraudAlertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        fraudRuleService.evaluate(event);

        verify(fraudAlertRepository).save(any(FraudAlert.class));
        verify(eventPublisher).alertCreated(any(FraudAlert.class));
    }

    @Test
    void moreThanFiveTransfersInTenMinutesCreatesHighVelocityAlert() {
        TransactionCreatedEvent event = event(TransactionType.TRANSFER, new BigDecimal("10.00"));
        when(ledgerEntryRepository.existsByTransactionIdAndEntryType(event.transactionId(), LedgerEntryType.DEBIT)).thenReturn(true);
        when(transactionRepository.countRecentTransfersByCustomer(7L, event.createdAt().minusMinutes(10), event.createdAt())).thenReturn(6L);
        when(fraudAlertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        fraudRuleService.evaluate(event);

        verify(fraudAlertRepository).save(any(FraudAlert.class));
        verify(eventPublisher).alertCreated(any(FraudAlert.class));
    }

    @Test
    void duplicateKafkaDeliveryDoesNotCreateDuplicateAlert() {
        TransactionCreatedEvent event = event(TransactionType.DEPOSIT, new BigDecimal("10000.01"));
        when(fraudAlertRepository.existsByTransactionIdAndRuleCode(event.transactionId(), FraudRuleCode.LARGE_TRANSACTION))
                .thenReturn(false, true);
        when(fraudAlertRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        fraudRuleService.evaluate(event);
        fraudRuleService.evaluate(event);

        verify(fraudAlertRepository, times(1)).save(any(FraudAlert.class));
        verify(eventPublisher, times(1)).alertCreated(any(FraudAlert.class));
    }

    private TransactionCreatedEvent event(TransactionType type, BigDecimal amount) {
        return new TransactionCreatedEvent(
                99L,
                11L,
                7L,
                type,
                amount,
                TransactionStatus.POSTED,
                "fraud-test",
                OffsetDateTime.now()
        );
    }
}
