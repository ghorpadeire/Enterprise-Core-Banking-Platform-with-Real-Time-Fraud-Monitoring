CREATE TABLE fraud_alerts (
    id BIGSERIAL PRIMARY KEY,
    transaction_id BIGINT NOT NULL REFERENCES transactions(id),
    account_id BIGINT NOT NULL REFERENCES accounts(id),
    customer_id BIGINT NOT NULL REFERENCES customers(id),
    rule_code VARCHAR(60) NOT NULL,
    severity VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    assigned_to VARCHAR(100),
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ,
    CONSTRAINT chk_fraud_alerts_rule CHECK (rule_code IN ('LARGE_TRANSACTION', 'HIGH_VELOCITY')),
    CONSTRAINT chk_fraud_alerts_severity CHECK (severity IN ('CRITICAL', 'HIGH')),
    CONSTRAINT chk_fraud_alerts_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT uq_fraud_alert_transaction_rule UNIQUE (transaction_id, rule_code)
);

CREATE INDEX idx_fraud_alerts_status_created ON fraud_alerts(status, created_at DESC);
CREATE INDEX idx_fraud_alerts_customer_created ON fraud_alerts(customer_id, created_at DESC);
CREATE INDEX idx_transactions_customer_velocity ON transactions(account_id, txn_type, status, created_at DESC);
