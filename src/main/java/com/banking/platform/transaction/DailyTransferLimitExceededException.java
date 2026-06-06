package com.banking.platform.transaction;

public class DailyTransferLimitExceededException extends RuntimeException {

    public DailyTransferLimitExceededException(Long accountId) {
        super("Account %d daily transfer limit would be exceeded".formatted(accountId));
    }
}
