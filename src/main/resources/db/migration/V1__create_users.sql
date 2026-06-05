CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_users_role CHECK (role IN ('CUSTOMER', 'SUPPORT_AGENT', 'FRAUD_ANALYST', 'ADMIN')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'LOCKED', 'DISABLED'))
);

CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_status ON users(status);

-- DEV ONLY: demo users use password "password"; replace this seed strategy before any non-local deployment.
INSERT INTO users (username, password_hash, role, status) VALUES
('admin', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhiuUrhziE41sMPopx6AE7oz7IYcWPZC', 'ADMIN', 'ACTIVE'),
('support', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhiuUrhziE41sMPopx6AE7oz7IYcWPZC', 'SUPPORT_AGENT', 'ACTIVE'),
('analyst', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhiuUrhziE41sMPopx6AE7oz7IYcWPZC', 'FRAUD_ANALYST', 'ACTIVE'),
('customer', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhiuUrhziE41sMPopx6AE7oz7IYcWPZC', 'CUSTOMER', 'ACTIVE');
