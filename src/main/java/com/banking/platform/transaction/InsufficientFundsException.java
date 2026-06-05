package com.banking.platform.transaction;

public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(Long accountId) {
        super("Account %d has insufficient funds".formatted(accountId));
    }
}
