package com.banking.platform.transaction;

import com.banking.platform.common.ApiResponse;
import com.banking.platform.transaction.dto.MoneyMovementRequest;
import com.banking.platform.transaction.dto.TransactionResponse;
import com.banking.platform.transaction.dto.TransferRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    ApiResponse<TransactionResult> deposit(@Valid @RequestBody MoneyMovementRequest request) {
        return ApiResponse.success(transactionService.deposit(new MoneyMovementCommand(request.accountId(), request.amount(), request.referenceId())));
    }

    @PostMapping("/withdraw")
    ApiResponse<TransactionResult> withdraw(@Valid @RequestBody MoneyMovementRequest request) {
        return ApiResponse.success(transactionService.withdraw(new MoneyMovementCommand(request.accountId(), request.amount(), request.referenceId())));
    }

    @PostMapping("/transfer")
    ApiResponse<TransferResult> transfer(@Valid @RequestBody TransferRequest request,
                                         @RequestHeader("X-Idempotency-Key") String idempotencyKey) {
        return ApiResponse.success(transactionService.transfer(new TransferCommand(
                request.fromAccountId(),
                request.toAccountId(),
                request.amount(),
                request.referenceId(),
                idempotencyKey
        )));
    }

    @GetMapping("/account/{id}")
    ApiResponse<Page<TransactionResponse>> history(@PathVariable Long id, Pageable pageable) {
        return ApiResponse.success(transactionService.history(id, pageable));
    }
}
