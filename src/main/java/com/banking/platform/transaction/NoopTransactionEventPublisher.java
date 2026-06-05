package com.banking.platform.transaction;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;

@Component
@ConditionalOnMissingBean(TransactionEventPublisher.class)
class NoopTransactionEventPublisher implements TransactionEventPublisher {

    @Override
    public void transactionCreated(BankingTransaction transaction) {
        // TODO replace direct no-op publisher with a transactional outbox before production use.
    }
}
