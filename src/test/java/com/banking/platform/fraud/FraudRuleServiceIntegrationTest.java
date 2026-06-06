package com.banking.platform.fraud;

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
import com.banking.platform.transaction.BankingTransaction;
import com.banking.platform.transaction.LedgerEntryRepository;
import com.banking.platform.transaction.MoneyMovementCommand;
import com.banking.platform.transaction.TransactionEventPublisher;
import com.banking.platform.transaction.TransactionRepository;
import com.banking.platform.transaction.TransactionService;
import com.banking.platform.transaction.TransferCommand;
import com.banking.platform.transaction.TransferRepository;
import com.banking.platform.transaction.event.TransactionCreatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration")
@Testcontainers
class FraudRuleServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17")
            .withDatabaseName("banking_fraud_test")
            .withUsername("banking")
            .withPassword("banking");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    FraudRuleService fraudRuleService;

    @Autowired
    TransactionService transactionService;

    @Autowired
    FraudAlertRepository fraudAlertRepository;

    @Autowired
    LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    TransferRepository transferRepository;

    @Autowired
    TransactionRepository transactionRepository;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    CustomerRepository customerRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @MockBean
    TransactionEventPublisher transactionEventPublisher;

    @MockBean
    FraudAlertEventPublisher fraudAlertEventPublisher;

    Account source;
    Account destination;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("TRUNCATE TABLE audit_logs RESTART IDENTITY");
        fraudAlertRepository.deleteAll();
        ledgerEntryRepository.deleteAll();
        transferRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userRepository.deleteAll();

        User user = userRepository.save(new User("fraud-integration", "hash", Role.CUSTOMER, UserStatus.ACTIVE));
        Customer customer = customerRepository.save(new Customer(user, "Fraud Integration", "fraud@example.com", "+353300000", KycStatus.VERIFIED));
        source = accountRepository.save(new Account(customer, "IE-FRAUD-001", AccountType.CURRENT, new BigDecimal("50000.00")));
        destination = accountRepository.save(new Account(customer, "IE-FRAUD-002", AccountType.CURRENT, new BigDecimal("50000.00")));
    }

    @Test
    void largeTransactionPersistsCriticalAlert() {
        Long transactionId = transactionService.deposit(new MoneyMovementCommand(source.getId(), new BigDecimal("10000.01"), "large")).transactionId();
        BankingTransaction transaction = transactionRepository.findById(transactionId).orElseThrow();

        fraudRuleService.evaluate(event(transaction));

        FraudAlert alert = fraudAlertRepository.findAll().getFirst();
        assertThat(alert.getRuleCode()).isEqualTo(FraudRuleCode.LARGE_TRANSACTION);
        assertThat(alert.getSeverity()).isEqualTo(FraudSeverity.CRITICAL);
        verify(fraudAlertEventPublisher).alertCreated(any(FraudAlert.class));
    }

    @Test
    void sixthOutgoingTransferWithinTenMinutesPersistsHighVelocityAlert() {
        transactionService.deposit(new MoneyMovementCommand(source.getId(), new BigDecimal("1000.00"), "velocity-seed"));
        Long sixthWithdrawalTransactionId = null;
        for (int index = 1; index <= 6; index++) {
            sixthWithdrawalTransactionId = transactionService.transfer(new TransferCommand(
                    source.getId(),
                    destination.getId(),
                    new BigDecimal("10.00"),
                    "velocity-" + index,
                    "velocity-idem-" + index
            )).withdrawalTransactionId();
        }
        BankingTransaction sixthTransfer = transactionRepository.findById(sixthWithdrawalTransactionId).orElseThrow();

        fraudRuleService.evaluate(event(sixthTransfer));

        FraudAlert alert = fraudAlertRepository.findAll().getFirst();
        assertThat(alert.getRuleCode()).isEqualTo(FraudRuleCode.HIGH_VELOCITY);
        assertThat(alert.getSeverity()).isEqualTo(FraudSeverity.HIGH);
    }

    private TransactionCreatedEvent event(BankingTransaction transaction) {
        return new TransactionCreatedEvent(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getAccount().getCustomer().getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getReferenceId(),
                transaction.getCreatedAt()
        );
    }
}
