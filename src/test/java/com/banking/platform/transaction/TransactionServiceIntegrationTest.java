package com.banking.platform.transaction;

import com.banking.platform.account.Account;
import com.banking.platform.account.AccountRepository;
import com.banking.platform.account.AccountType;
import com.banking.platform.auth.Role;
import com.banking.platform.auth.User;
import com.banking.platform.auth.UserRepository;
import com.banking.platform.auth.UserStatus;
import com.banking.platform.customer.Customer;
import com.banking.platform.customer.CustomerRepository;
import com.banking.platform.customer.KycStatus;
import com.banking.platform.fraud.FraudAlertEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "banking.kafka.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
@Testcontainers
class TransactionServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17")
            .withDatabaseName("banking_test")
            .withUsername("banking")
            .withPassword("banking");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    TransactionService transactionService;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    TransactionRepository transactionRepository;

    @Autowired
    LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    TransferRepository transferRepository;

    @MockBean
    TransactionEventPublisher transactionEventPublisher;

    @MockBean
    FraudAlertEventPublisher fraudAlertEventPublisher;

    Account account;
    Account destinationAccount;

    @BeforeEach
    void setUp() {
        ledgerEntryRepository.deleteAll();
        transferRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userRepository.deleteAll();

        User user = userRepository.save(new User("money-test", "hash", Role.CUSTOMER, UserStatus.ACTIVE));
        Customer customer = customerRepository.save(new Customer(user, "Money Test", "money@example.com", "+353100000", KycStatus.VERIFIED));
        account = accountRepository.save(new Account(customer, "IE000001", AccountType.CURRENT, new BigDecimal("5000.00")));
        destinationAccount = accountRepository.save(new Account(customer, "IE000002", AccountType.CURRENT, new BigDecimal("5000.00")));
    }

    @Test
    void depositCreditsLedgerAndAccountBalance() {
        TransactionResult result = transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("125.50"), "dep-1"));

        Account updated = accountRepository.findById(account.getId()).orElseThrow();
        List<LedgerEntry> entries = ledgerEntryRepository.findByTransactionId(result.transactionId());

        assertThat(result.status()).isEqualTo(TransactionStatus.POSTED);
        assertThat(updated.getAvailableBalance()).isEqualByComparingTo("125.50");
        assertThat(updated.getLedgerBalance()).isEqualByComparingTo("125.50");
        assertThat(entries).hasSize(1);
        assertThat(entries.getFirst().getEntryType()).isEqualTo(LedgerEntryType.CREDIT);
        assertThat(entries.getFirst().getBalanceAfter()).isEqualByComparingTo("125.50");
    }

    @Test
    void depositGeneratesReferenceWhenClientOmitsIt() {
        TransactionResult result = transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("5.00"), null));

        assertThat(result.referenceId()).isNotBlank();
        assertThat(transactionRepository.findById(result.transactionId()).orElseThrow().getReferenceId()).isEqualTo(result.referenceId());
    }

    @Test
    void withdrawRejectsInsufficientFundsWithoutLedgerEntry() {
        assertThatThrownBy(() -> transactionService.withdraw(new MoneyMovementCommand(account.getId(), new BigDecimal("1.00"), "wd-1")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(transactionRepository.findAll()).isEmpty();
        assertThat(ledgerEntryRepository.findAll()).isEmpty();
    }

    @Test
    void rejectsAmountWithMoreThanTwoFractionDigitsInsteadOfRounding() {
        assertThatThrownBy(() -> transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("10.005"), "precision")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal");

        assertThat(transactionRepository.findAll()).isEmpty();
        assertThat(ledgerEntryRepository.findAll()).isEmpty();
    }

    @Test
    void frozenAccountPersistsFailedTransactionWithoutLedgerEntry() {
        account.freeze();
        accountRepository.saveAndFlush(account);

        assertThatThrownBy(() -> transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("10.00"), "frozen-dep")))
                .isInstanceOf(FrozenAccountException.class);

        List<BankingTransaction> transactions = transactionRepository.findAll();
        assertThat(transactions).hasSize(1);
        assertThat(transactions.getFirst().getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(ledgerEntryRepository.findAll()).isEmpty();
        verify(transactionEventPublisher).transactionCreated(argThat(transaction -> transaction.getStatus() == TransactionStatus.FAILED));
    }

    @Test
    void concurrentWithdrawalsDoNotLoseUpdate() throws Exception {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("100.00"), "seed"));

        int workers = 10;
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(workers)) {
            for (int i = 0; i < workers; i++) {
                int index = i;
                executor.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        transactionService.withdraw(new MoneyMovementCommand(account.getId(), new BigDecimal("15.00"), "wd-" + index));
                        successCount.incrementAndGet();
                    } catch (InsufficientFundsException ignored) {
                    }
                    return null;
                });
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        }

        Account updated = accountRepository.findById(account.getId()).orElseThrow();
        assertThat(successCount.get()).isEqualTo(6);
        assertThat(updated.getAvailableBalance()).isEqualByComparingTo("10.00");
        assertThat(ledgerEntryRepository.findAll()).hasSize(7);
    }

    @Test
    void transferDebitsAndCreditsAccountsAtomically() {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("250.00"), "seed-transfer"));

        TransferResult result = transactionService.transfer(new TransferCommand(
                account.getId(),
                destinationAccount.getId(),
                new BigDecimal("75.00"),
                "transfer-ref",
                "idem-1"
        ));

        Account source = accountRepository.findById(account.getId()).orElseThrow();
        Account destination = accountRepository.findById(destinationAccount.getId()).orElseThrow();

        assertThat(result.status()).isEqualTo(TransferStatus.POSTED);
        assertThat(source.getAvailableBalance()).isEqualByComparingTo("175.00");
        assertThat(destination.getAvailableBalance()).isEqualByComparingTo("75.00");
        assertThat(ledgerEntryRepository.findAll()).hasSize(3);
    }

    @Test
    void duplicateIdempotencyKeyReturnsOriginalTransferWithoutDoubleMovingMoney() {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("250.00"), "seed-idem"));

        TransferCommand command = new TransferCommand(
                account.getId(),
                destinationAccount.getId(),
                new BigDecimal("75.00"),
                "transfer-ref",
                "idem-duplicate"
        );

        TransferResult first = transactionService.transfer(command);
        TransferResult duplicate = transactionService.transfer(command);

        Account source = accountRepository.findById(account.getId()).orElseThrow();
        Account destination = accountRepository.findById(destinationAccount.getId()).orElseThrow();

        assertThat(duplicate.transferId()).isEqualTo(first.transferId());
        assertThat(source.getAvailableBalance()).isEqualByComparingTo("175.00");
        assertThat(destination.getAvailableBalance()).isEqualByComparingTo("75.00");
        assertThat(ledgerEntryRepository.findAll()).hasSize(3);
    }

    @Test
    void reusedIdempotencyKeyWithDifferentPayloadIsRejected() {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("250.00"), "seed-idem-conflict"));
        transactionService.transfer(new TransferCommand(
                account.getId(), destinationAccount.getId(), new BigDecimal("75.00"), "first", "idem-conflict"));

        assertThatThrownBy(() -> transactionService.transfer(new TransferCommand(
                account.getId(), destinationAccount.getId(), new BigDecimal("76.00"), "different", "idem-conflict")))
                .isInstanceOf(IdempotencyConflictException.class);

        assertThat(accountRepository.findById(account.getId()).orElseThrow().getAvailableBalance()).isEqualByComparingTo("175.00");
        assertThat(transferRepository.count()).isEqualTo(1);
    }

    @Test
    void transferRejectsAmountThatWouldExceedDailyLimit() {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("6000.00"), "daily-limit-seed"));
        transactionService.transfer(new TransferCommand(
                account.getId(), destinationAccount.getId(), new BigDecimal("5000.00"), "daily-limit-first", "daily-limit-idem-1"));

        assertThatThrownBy(() -> transactionService.transfer(new TransferCommand(
                account.getId(), destinationAccount.getId(), new BigDecimal("0.01"), "daily-limit-second", "daily-limit-idem-2")))
                .isInstanceOf(DailyTransferLimitExceededException.class);

        assertThat(accountRepository.findById(account.getId()).orElseThrow().getAvailableBalance()).isEqualByComparingTo("1000.00");
        assertThat(transferRepository.count()).isEqualTo(1);
    }

    @Test
    void concurrentDuplicateIdempotencyKeyReturnsSameTransferWithoutDoubleMovingMoney() throws Exception {
        transactionService.deposit(new MoneyMovementCommand(account.getId(), new BigDecimal("250.00"), "seed-concurrent-idem"));
        TransferCommand command = new TransferCommand(
                account.getId(),
                destinationAccount.getId(),
                new BigDecimal("75.00"),
                "concurrent-transfer-ref",
                "idem-concurrent"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<TransferResult> first = new AtomicReference<>();
        AtomicReference<TransferResult> second = new AtomicReference<>();
        try (var executor = Executors.newFixedThreadPool(2)) {
            executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                first.set(transactionService.transfer(command));
                return null;
            });
            executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                second.set(transactionService.transfer(command));
                return null;
            });

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(first.get().transferId()).isEqualTo(second.get().transferId());
        assertThat(accountRepository.findById(account.getId()).orElseThrow().getAvailableBalance()).isEqualByComparingTo("175.00");
        assertThat(accountRepository.findById(destinationAccount.getId()).orElseThrow().getAvailableBalance()).isEqualByComparingTo("75.00");
        assertThat(transferRepository.count()).isEqualTo(1);
    }
}
