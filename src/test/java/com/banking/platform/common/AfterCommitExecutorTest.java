package com.banking.platform.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class AfterCommitExecutorTest {

    AfterCommitExecutor executor = new AfterCommitExecutor();

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void executesImmediatelyWhenNoTransactionSynchronizationExists() {
        AtomicBoolean executed = new AtomicBoolean();

        executor.execute(() -> executed.set(true));

        assertThat(executed).isTrue();
    }

    @Test
    void defersActionUntilTransactionCommits() {
        TransactionSynchronizationManager.initSynchronization();
        AtomicBoolean executed = new AtomicBoolean();

        executor.execute(() -> executed.set(true));

        assertThat(executed).isFalse();
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(executed).isTrue();
    }
}
