package com.banking.platform.transaction;

import com.banking.platform.account.Account;
import com.banking.platform.account.AccountRepository;
import com.banking.platform.account.AccountStatus;
import com.banking.platform.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionEventPublisher transactionEventPublisher;

    public TransactionService(AccountRepository accountRepository,
                              TransactionRepository transactionRepository,
                              LedgerEntryRepository ledgerEntryRepository,
                              TransactionEventPublisher transactionEventPublisher) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transactionEventPublisher = transactionEventPublisher;
    }

    @Transactional
    public TransactionResult deposit(MoneyMovementCommand command) {
        BigDecimal amount = normalizeAmount(command.amount());
        Account account = lockedAccount(command.accountId());
        ensureCanMoveMoney(account);

        account.credit(amount);
        BankingTransaction transaction = transactionRepository.save(
                new BankingTransaction(account, TransactionType.DEPOSIT, amount, TransactionStatus.POSTED, command.referenceId()));
        ledgerEntryRepository.save(new LedgerEntry(account, transaction, LedgerEntryType.CREDIT, amount, account.getLedgerBalance()));
        transactionEventPublisher.transactionCreated(transaction);
        return toResult(transaction);
    }

    @Transactional
    public TransactionResult withdraw(MoneyMovementCommand command) {
        BigDecimal amount = normalizeAmount(command.amount());
        Account account = lockedAccount(command.accountId());
        ensureCanMoveMoney(account);
        if (account.getAvailableBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(account.getId());
        }

        account.debit(amount);
        BankingTransaction transaction = transactionRepository.save(
                new BankingTransaction(account, TransactionType.WITHDRAWAL, amount, TransactionStatus.POSTED, command.referenceId()));
        ledgerEntryRepository.save(new LedgerEntry(account, transaction, LedgerEntryType.DEBIT, amount, account.getLedgerBalance()));
        transactionEventPublisher.transactionCreated(transaction);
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

    private BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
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
}
