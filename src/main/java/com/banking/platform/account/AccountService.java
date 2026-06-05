package com.banking.platform.account;

import com.banking.platform.account.dto.AccountResponse;
import com.banking.platform.account.dto.OpenAccountRequest;
import com.banking.platform.audit.AuditService;
import com.banking.platform.common.NotFoundException;
import com.banking.platform.customer.Customer;
import com.banking.platform.customer.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AuditService auditService;

    public AccountService(AccountRepository accountRepository, CustomerRepository customerRepository, AuditService auditService) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.auditService = auditService;
    }

    @Transactional
    public AccountResponse open(OpenAccountRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer %d was not found".formatted(request.customerId())));
        BigDecimal limit = request.dailyTransferLimit() == null ? new BigDecimal("5000.00") : request.dailyTransferLimit();
        String accountNumber = request.accountNumber() == null || request.accountNumber().isBlank()
                ? "ACC%012d".formatted(Math.abs(System.nanoTime() % 1_000_000_000_000L))
                : request.accountNumber();
        Account account = accountRepository.save(new Account(customer, accountNumber, request.accountType(), limit));
        auditService.log("ACCOUNT_OPENED", "ACCOUNT", account.getId(), "Account opened for customer " + customer.getId());
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long id) {
        return accountRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Account %d was not found".formatted(id)));
    }

    @Transactional
    public AccountResponse freeze(Long id) {
        Account account = accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Account %d was not found".formatted(id)));
        account.freeze();
        auditService.log("ACCOUNT_FROZEN", "ACCOUNT", account.getId(), "Account frozen");
        return toResponse(account);
    }

    @Transactional
    public AccountResponse unfreeze(Long id) {
        Account account = accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Account %d was not found".formatted(id)));
        account.unfreeze();
        auditService.log("ACCOUNT_UNFROZEN", "ACCOUNT", account.getId(), "Account unfrozen");
        return toResponse(account);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getCustomer().getId(),
                account.getAccountNumber(),
                account.getAccountType(),
                account.getStatus(),
                account.getAvailableBalance(),
                account.getLedgerBalance(),
                account.getDailyTransferLimit()
        );
    }
}
