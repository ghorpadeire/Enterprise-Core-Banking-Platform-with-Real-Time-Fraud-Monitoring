package com.banking.platform.transaction;

import org.springframework.stereotype.Component;

@Component
class NoopTransactionEventPublisher implements TransactionEventPublisher {

    @Override
    public void transactionCreated(BankingTransaction transaction) {
        // TODO replace direct no-op publisher with a transactional outbox before production use.
    }
}
