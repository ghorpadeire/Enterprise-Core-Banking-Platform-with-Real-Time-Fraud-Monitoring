package com.banking.platform.transaction;

public interface TransactionEventPublisher {

    void transactionCreated(BankingTransaction transaction);
}
