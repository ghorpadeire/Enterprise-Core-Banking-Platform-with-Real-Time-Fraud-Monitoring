package com.banking.platform.account;

import com.banking.platform.account.dto.AccountResponse;
import com.banking.platform.account.dto.OpenAccountRequest;
import com.banking.platform.common.ApiResponse;
import com.banking.platform.transaction.TransactionService;
import com.banking.platform.transaction.dto.TransactionResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @PostMapping
    ApiResponse<AccountResponse> open(@Valid @RequestBody OpenAccountRequest request) {
        return ApiResponse.success("Account opened", accountService.open(request));
    }

    @GetMapping("/{id}")
    ApiResponse<AccountResponse> get(@PathVariable Long id) {
        return ApiResponse.success(accountService.get(id));
    }

    @PutMapping("/{id}/freeze")
    ApiResponse<AccountResponse> freeze(@PathVariable Long id) {
        return ApiResponse.success("Account frozen", accountService.freeze(id));
    }

    @PutMapping("/{id}/unfreeze")
    ApiResponse<AccountResponse> unfreeze(@PathVariable Long id) {
        return ApiResponse.success("Account unfrozen", accountService.unfreeze(id));
    }

    @GetMapping("/{id}/statement")
    ApiResponse<Page<TransactionResponse>> statement(@PathVariable Long id, Pageable pageable) {
        return ApiResponse.success(transactionService.history(id, pageable));
    }
}
