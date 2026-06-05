package com.banking.platform.fraud;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(FraudAlertEventPublisher.class)
class NoopFraudAlertEventPublisher implements FraudAlertEventPublisher {

    @Override
    public void alertCreated(FraudAlert alert) {
    }
}
