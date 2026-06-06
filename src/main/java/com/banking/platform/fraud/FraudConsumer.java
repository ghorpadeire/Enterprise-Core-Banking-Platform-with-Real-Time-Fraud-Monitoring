package com.banking.platform.fraud;

import com.banking.platform.transaction.event.TransactionCreatedEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "banking.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class FraudConsumer {

    private final FraudRuleService fraudRuleService;

    public FraudConsumer(FraudRuleService fraudRuleService) {
        this.fraudRuleService = fraudRuleService;
    }

    @KafkaListener(topics = "${banking.kafka.topics.transactions-created}", groupId = "${spring.kafka.consumer.group-id}")
    public void onTransactionCreated(TransactionCreatedEvent event) {
        fraudRuleService.evaluate(event);
    }
}
