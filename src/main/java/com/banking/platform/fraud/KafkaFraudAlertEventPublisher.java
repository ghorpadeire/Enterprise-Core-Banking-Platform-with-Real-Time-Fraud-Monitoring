package com.banking.platform.fraud;

import com.banking.platform.fraud.event.FraudAlertCreatedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBean(KafkaTemplate.class)
class KafkaFraudAlertEventPublisher implements FraudAlertEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String topic;

    KafkaFraudAlertEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                  @Value("${banking.kafka.topics.fraud-alerts-created}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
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
        kafkaTemplate.send(topic, alert.getAccountId().toString(), event);
    }
}
