package com.banking.platform.transaction;

public class FrozenAccountException extends RuntimeException {

    public FrozenAccountException(Long accountId) {
        super("Account %d is frozen".formatted(accountId));
    }
}
