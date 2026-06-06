package com.banking.platform.fraud;

import com.banking.platform.common.AfterCommitExecutor;
import com.banking.platform.fraud.event.FraudAlertCreatedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "banking.kafka.enabled", havingValue = "true", matchIfMissing = true)
class KafkaFraudAlertEventPublisher implements FraudAlertEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AfterCommitExecutor afterCommitExecutor;
    private final String topic;

    KafkaFraudAlertEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                  AfterCommitExecutor afterCommitExecutor,
                                  @Value("${banking.kafka.topics.fraud-alerts-created}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.afterCommitExecutor = afterCommitExecutor;
        this.topic = topic;
    }

    @Override
    public void alertCreated(FraudAlert alert) {
        FraudAlertCreatedEvent event = new FraudAlertCreatedEvent(
                alert.getId(),
                alert.getTransactionId(),
                alert.getAccountId(),
                alert.getCustomerId(),
                alert.getRuleCode(),
                alert.getSeverity(),
                alert.getCreatedAt()
        );
        afterCommitExecutor.execute(() -> kafkaTemplate.send(topic, event.accountId().toString(), event));
    }
}
