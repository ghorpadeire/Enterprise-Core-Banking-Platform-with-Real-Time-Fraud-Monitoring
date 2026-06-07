package com.banking.platform.transaction;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("Idempotency key %s was already used for a different transfer".formatted(idempotencyKey));
    }
}
