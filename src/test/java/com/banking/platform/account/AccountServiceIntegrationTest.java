package com.banking.platform.account;

import com.banking.platform.account.dto.AccountResponse;
import com.banking.platform.account.dto.OpenAccountRequest;
import com.banking.platform.auth.Role;
import com.banking.platform.auth.User;
import com.banking.platform.auth.UserRepository;
import com.banking.platform.auth.UserStatus;
import com.banking.platform.customer.Customer;
import com.banking.platform.customer.CustomerRepository;
import com.banking.platform.customer.KycStatus;
import com.banking.platform.fraud.FraudAlertEventPublisher;
import com.banking.platform.transaction.TransactionEventPublisher;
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

@SpringBootTest(properties = {
        "banking.kafka.enabled=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
@Testcontainers
class AccountServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17")
            .withDatabaseName("banking_account_test")
            .withUsername("banking")
            .withPassword("banking");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    AccountService accountService;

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

    Customer customer;
    long auditLogBaseline;

    @BeforeEach
    void setUp() {
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userRepository.deleteAll();

        User user = userRepository.save(new User("account-test", "hash", Role.CUSTOMER, UserStatus.ACTIVE));
        customer = customerRepository.save(new Customer(user, "Account Test", "account@example.com", "+353200000", KycStatus.VERIFIED));
        auditLogBaseline = auditLogCount();
    }

    @Test
    void opensAccountWithZeroBalancesAndConfiguredLimit() {
        AccountResponse response = accountService.open(new OpenAccountRequest(
                customer.getId(),
                "IE-ACCOUNT-001",
                AccountType.CURRENT,
                new BigDecimal("7500.00")
        ));

        Account account = accountRepository.findById(response.id()).orElseThrow();
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.getAvailableBalance()).isEqualByComparingTo("0.00");
        assertThat(account.getLedgerBalance()).isEqualByComparingTo("0.00");
        assertThat(account.getDailyTransferLimit()).isEqualByComparingTo("7500.00");
        assertThat(auditLogCount()).isEqualTo(auditLogBaseline + 1);
    }

    @Test
    void freezesAndUnfreezesAccount() {
        AccountResponse opened = accountService.open(new OpenAccountRequest(
                customer.getId(),
                "IE-ACCOUNT-002",
                AccountType.SAVINGS,
                new BigDecimal("5000.00")
        ));

        assertThat(accountService.freeze(opened.id()).status()).isEqualTo(AccountStatus.FROZEN);
        assertThat(accountService.unfreeze(opened.id()).status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(auditLogCount()).isEqualTo(auditLogBaseline + 3);
    }

    private long auditLogCount() {
        Long count = jdbcTemplate.queryForObject("SELECT count(*) FROM audit_logs", Long.class);
        return count == null ? 0 : count;
    }
}
