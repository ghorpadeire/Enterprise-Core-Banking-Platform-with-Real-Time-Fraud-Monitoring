package com.banking.platform.account;

import com.banking.platform.account.dto.AccountResponse;
import com.banking.platform.account.dto.OpenAccountRequest;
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

    public AccountService(AccountRepository accountRepository, CustomerRepository customerRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional
    public AccountResponse open(OpenAccountRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Customer %d was not found".formatted(request.customerId())));
        BigDecimal limit = request.dailyTransferLimit() == null ? new BigDecimal("5000.00") : request.dailyTransferLimit();
        String accountNumber = request.accountNumber() == null || request.accountNumber().isBlank()
                ? "ACC%012d".formatted(Math.abs(System.nanoTime() % 1_000_000_000_000L))
                : request.accountNumber();
        return toResponse(accountRepository.save(new Account(customer, accountNumber, request.accountType(), limit)));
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
        return toResponse(account);
    }

    @Transactional
    public AccountResponse unfreeze(Long id) {
        Account account = accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Account %d was not found".formatted(id)));
        account.unfreeze();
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
