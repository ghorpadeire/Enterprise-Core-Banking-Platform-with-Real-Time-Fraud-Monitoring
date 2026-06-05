package com.banking.platform.transaction;

import com.banking.platform.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_account_id", nullable = false)
    private Account fromAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_account_id", nullable = false)
    private Account toAccount;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "withdrawal_transaction_id")
    private BankingTransaction withdrawalTransaction;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposit_transaction_id")
    private BankingTransaction depositTransaction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected Transfer() {
    }

    public Transfer(Account fromAccount,
                    Account toAccount,
                    BankingTransaction withdrawalTransaction,
                    BankingTransaction depositTransaction,
                    BigDecimal amount,
                    TransferStatus status,
                    String idempotencyKey) {
        this.fromAccount = fromAccount;
        this.toAccount = toAccount;
        this.withdrawalTransaction = withdrawalTransaction;
        this.depositTransaction = depositTransaction;
        this.amount = amount;
        this.status = status;
        this.idempotencyKey = idempotencyKey;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Account getFromAccount() {
        return fromAccount;
    }

    public Account getToAccount() {
        return toAccount;
    }

    public BankingTransaction getWithdrawalTransaction() {
        return withdrawalTransaction;
    }

    public BankingTransaction getDepositTransaction() {
        return depositTransaction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
