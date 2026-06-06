package com.banking.platform.transaction;

import com.banking.platform.common.AfterCommitExecutor;
import com.banking.platform.transaction.event.TransactionCreatedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "banking.kafka.enabled", havingValue = "true", matchIfMissing = true)
class KafkaTransactionEventPublisher implements TransactionEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final AfterCommitExecutor afterCommitExecutor;
    private final String topic;

    KafkaTransactionEventPublisher(KafkaTemplate<String, Object> kafkaTemplate,
                                   AfterCommitExecutor afterCommitExecutor,
                                   @Value("${banking.kafka.topics.transactions-created}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.afterCommitExecutor = afterCommitExecutor;
        this.topic = topic;
    }

    @Override
    public void transactionCreated(BankingTransaction transaction) {
        TransactionCreatedEvent event = new TransactionCreatedEvent(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getAccount().getCustomer().getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getReferenceId(),
                transaction.getCreatedAt()
        );
        afterCommitExecutor.execute(() -> kafkaTemplate.send(topic, event.accountId().toString(), event));
    }
}
