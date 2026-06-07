package com.banking.platform.transaction;

import com.banking.platform.account.Account;
import com.banking.platform.account.AccountRepository;
import com.banking.platform.account.AccountStatus;
import com.banking.platform.audit.AuditService;
import com.banking.platform.common.NotFoundException;
import com.banking.platform.transaction.dto.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneOffset;
import java.time.OffsetDateTime;
import java.util.UUID;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransferRepository transferRepository;
    private final IdempotencyLockService idempotencyLockService;
    private final TransactionEventPublisher transactionEventPublisher;
    private final AuditService auditService;

    public TransactionService(AccountRepository accountRepository,
                              TransactionRepository transactionRepository,
                              LedgerEntryRepository ledgerEntryRepository,
                              TransferRepository transferRepository,
                              IdempotencyLockService idempotencyLockService,
                              TransactionEventPublisher transactionEventPublisher,
                              AuditService auditService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transferRepository = transferRepository;
        this.idempotencyLockService = idempotencyLockService;
        this.transactionEventPublisher = transactionEventPublisher;
        this.auditService = auditService;
    }

    @Transactional(noRollbackFor = FrozenAccountException.class)
    public TransactionResult deposit(MoneyMovementCommand command) {
        BigDecimal amount = normalizeAmount(command.amount());
        String referenceId = normalizeReferenceId(command.referenceId());
        Account account = lockedAccount(command.accountId());
        rejectIfFrozen(account, TransactionType.DEPOSIT, amount, referenceId);
        ensureCanMoveMoney(account);

        account.credit(amount);
        BankingTransaction transaction = transactionRepository.save(
                new BankingTransaction(account, TransactionType.DEPOSIT, amount, TransactionStatus.POSTED, referenceId));
        ledgerEntryRepository.save(new LedgerEntry(account, transaction, LedgerEntryType.CREDIT, amount, account.getLedgerBalance()));
        transactionEventPublisher.transactionCreated(transaction);
        auditService.log("TRANSACTION_DEPOSIT_POSTED", "TRANSACTION", transaction.getId(), "Deposit posted to account " + account.getId());
        return toResult(transaction);
    }

    @Transactional(noRollbackFor = FrozenAccountException.class)
    public TransferResult transfer(TransferCommand command) {
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new IllegalArgumentException("Idempotency key is required");
        }
        idempotencyLockService.lock(command.idempotencyKey());
        return transferRepository.findByIdempotencyKey(command.idempotencyKey())
                .map(transfer -> originalTransferResult(command, transfer))
                .orElseGet(() -> createTransfer(command));
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> history(Long accountId, Pageable pageable) {
        if (!accountRepository.existsById(accountId)) {
            throw new NotFoundException("Account %d was not found".formatted(accountId));
        }
        return transactionRepository.findByAccountIdOrderByCreatedAtDesc(accountId, pageable)
                .map(this::toResponse);
    }

    private TransferResult createTransfer(TransferCommand command) {
        BigDecimal amount = normalizeAmount(command.amount());
        String referenceId = normalizeReferenceId(command.referenceId());
        if (command.fromAccountId().equals(command.toAccountId())) {
            throw new IllegalArgumentException("Transfer accounts must be different");
        }

        Account firstLocked = lockedAccount(Math.min(command.fromAccountId(), command.toAccountId()));
        Account secondLocked = lockedAccount(Math.max(command.fromAccountId(), command.toAccountId()));
        Account fromAccount = firstLocked.getId().equals(command.fromAccountId()) ? firstLocked : secondLocked;
        Account toAccount = firstLocked.getId().equals(command.toAccountId()) ? firstLocked : secondLocked;

        rejectIfFrozen(fromAccount, TransactionType.TRANSFER, amount, referenceId);
        rejectIfFrozen(toAccount, TransactionType.TRANSFER, amount, referenceId);
        ensureCanMoveMoney(fromAccount);
        ensureCanMoveMoney(toAccount);
        ensureDailyTransferLimit(fromAccount, amount);
        if (fromAccount.getAvailableBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(fromAccount.getId());
        }

        fromAccount.debit(amount);
        toAccount.credit(amount);

        BankingTransaction withdrawal = transactionRepository.save(
                new BankingTransaction(fromAccount, TransactionType.TRANSFER, amount, TransactionStatus.POSTED, referenceId));
        BankingTransaction deposit = transactionRepository.save(
                new BankingTransaction(toAccount, TransactionType.TRANSFER, amount, TransactionStatus.POSTED, referenceId));
        ledgerEntryRepository.save(new LedgerEntry(fromAccount, withdrawal, LedgerEntryType.DEBIT, amount, fromAccount.getLedgerBalance()));
        ledgerEntryRepository.save(new LedgerEntry(toAccount, deposit, LedgerEntryType.CREDIT, amount, toAccount.getLedgerBalance()));
        Transfer transfer = transferRepository.save(new Transfer(
                fromAccount,
                toAccount,
                withdrawal,
                deposit,
                amount,
                TransferStatus.POSTED,
                command.idempotencyKey()
        ));
        transactionEventPublisher.transactionCreated(withdrawal);
        transactionEventPublisher.transactionCreated(deposit);
        auditService.log("TRANSFER_POSTED", "TRANSFER", transfer.getId(), "Transfer posted from account " + fromAccount.getId() + " to " + toAccount.getId());
        return toTransferResult(transfer);
    }

    @Transactional(noRollbackFor = FrozenAccountException.class)
    public TransactionResult withdraw(MoneyMovementCommand command) {
        BigDecimal amount = normalizeAmount(command.amount());
        String referenceId = normalizeReferenceId(command.referenceId());
        Account account = lockedAccount(command.accountId());
        rejectIfFrozen(account, TransactionType.WITHDRAWAL, amount, referenceId);
        ensureCanMoveMoney(account);
        if (account.getAvailableBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(account.getId());
        }

        account.debit(amount);
        BankingTransaction transaction = transactionRepository.save(
                new BankingTransaction(account, TransactionType.WITHDRAWAL, amount, TransactionStatus.POSTED, referenceId));
        ledgerEntryRepository.save(new LedgerEntry(account, transaction, LedgerEntryType.DEBIT, amount, account.getLedgerBalance()));
        transactionEventPublisher.transactionCreated(transaction);
        auditService.log("TRANSACTION_WITHDRAWAL_POSTED", "TRANSACTION", transaction.getId(), "Withdrawal posted from account " + account.getId());
        return toResult(transaction);
    }

    private Account lockedAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new NotFoundException("Account %d was not found".formatted(accountId)));
    }

    private void ensureCanMoveMoney(Account account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalStateException("Account %d is not active".formatted(account.getId()));
        }
    }

    private void rejectIfFrozen(Account account, TransactionType type, BigDecimal amount, String referenceId) {
        if (account.getStatus() == AccountStatus.FROZEN) {
            BankingTransaction failed = transactionRepository.save(
                    new BankingTransaction(account, type, amount, TransactionStatus.FAILED, referenceId));
            transactionEventPublisher.transactionCreated(failed);
            auditService.log("TRANSACTION_FAILED_FROZEN_ACCOUNT", "TRANSACTION", failed.getId(), "Frozen account attempt on account " + account.getId());
            throw new FrozenAccountException(account.getId());
        }
    }

    private BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Amount must have at most two decimal places", exception);
        }
    }

    private String normalizeReferenceId(String referenceId) {
        if (referenceId == null || referenceId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        if (referenceId.length() > 120) {
            throw new IllegalArgumentException("Reference id must be at most 120 characters");
        }
        return referenceId;
    }

    private void ensureDailyTransferLimit(Account account, BigDecimal amount) {
        OffsetDateTime startOfDay = OffsetDateTime.now(ZoneOffset.UTC).toLocalDate().atStartOfDay().atOffset(ZoneOffset.UTC);
        BigDecimal transferredToday = transactionRepository.sumOutgoingTransfers(account.getId(), startOfDay, startOfDay.plusDays(1));
        if (transferredToday.add(amount).compareTo(account.getDailyTransferLimit()) > 0) {
            throw new DailyTransferLimitExceededException(account.getId());
        }
    }

    private TransactionResult toResult(BankingTransaction transaction) {
        return new TransactionResult(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getType(),
                transaction.getStatus(),
                transaction.getAmount(),
                transaction.getReferenceId()
        );
    }

    private TransferResult toTransferResult(Transfer transfer) {
        return new TransferResult(
                transfer.getId(),
                transfer.getFromAccount().getId(),
                transfer.getToAccount().getId(),
                transfer.getWithdrawalTransaction().getId(),
                transfer.getDepositTransaction().getId(),
                transfer.getAmount(),
                transfer.getStatus(),
                transfer.getIdempotencyKey()
        );
    }

    private TransferResult originalTransferResult(TransferCommand command, Transfer transfer) {
        BigDecimal requestedAmount = normalizeAmount(command.amount());
        boolean sameRequest = transfer.getFromAccount().getId().equals(command.fromAccountId())
                && transfer.getToAccount().getId().equals(command.toAccountId())
                && transfer.getAmount().compareTo(requestedAmount) == 0;
        if (!sameRequest) {
            throw new IdempotencyConflictException(command.idempotencyKey());
        }
        return toTransferResult(transfer);
    }

    private TransactionResponse toResponse(BankingTransaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getReferenceId(),
                transaction.getCreatedAt()
        );
    }

}
