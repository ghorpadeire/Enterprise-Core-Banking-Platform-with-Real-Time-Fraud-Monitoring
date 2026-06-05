package com.banking.platform.fraud;

public interface FraudAlertEventPublisher {

    void alertCreated(FraudAlert alert);
}
