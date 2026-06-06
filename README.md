# Core Banking Platform with Fraud Monitoring

Portfolio backend for a core banking system built in thin vertical slices. It focuses on money correctness first: account rows are pessimistically locked for balance changes, ledger entries and balance updates happen in one database transaction, and transfers are idempotent.

## Stack

- Java 21, Spring Boot 3.3, Maven
- Spring Security with JWT access/refresh tokens
- PostgreSQL 17, Spring Data JPA, Flyway
- Kafka 3.x in KRaft mode
- JUnit 5, Mockito, Testcontainers
- Springdoc OpenAPI

## Package Map

- `auth`: JWT login and refresh, user details, security filter
- `customer`: onboarding and KYC status management
- `account`: account opening, balance view, freeze and unfreeze
- `transaction`: deposit, withdrawal, transfer, ledger entries, transaction history
- `fraud`: Kafka consumer, large transaction and high velocity rules, alert APIs
- `audit`: immutable plain-column audit log
- `common`: API wrapper, exceptions, global handler
- `config`: security, Kafka topics, OpenAPI groups

## Demo Credentials

Flyway seeds local demo users. Password is `password`.

| Username | Role |
| --- | --- |
| `admin` | `ADMIN` |
| `support` | `SUPPORT_AGENT` |
| `analyst` | `FRAUD_ANALYST` |
| `customer` | `CUSTOMER` |

These are dev-only seeds and should not be used outside local/demo environments.

## Run Locally

Use JDK 21+ for Maven. On this machine:

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.7.6-hotspot'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
```

Start the platform:

```bash
docker compose up --build
```

Swagger UI:

```text
http://localhost:8080/swagger-ui/index.html
```

Health:

```text
http://localhost:8080/actuator/health
```

## Key API Notes

- Login: `POST /api/v1/auth/login`
- Refresh: `POST /api/v1/auth/refresh`
- Transfer requires `X-Idempotency-Key`.
- Concurrent requests using the same idempotency key are serialized with a PostgreSQL transaction-scoped advisory lock and return the original transfer.
- Transfers enforce the source account's configured daily transfer limit using a UTC calendar-day window.
- Transaction history and fraud/audit lists are paginated with Spring `Pageable` parameters.
- Frozen account attempts persist a `FAILED` transaction and publish `banking.transactions.created`, but do not write ledger entries.
- Kafka transaction and fraud-alert events are dispatched only after the surrounding database transaction commits.

## Fraud Rules

Only two rules are intentionally implemented:

- `LARGE_TRANSACTION`: posted transaction amount greater than `10000.00` creates a `CRITICAL` alert.
- `HIGH_VELOCITY`: more than five outgoing transfer debits in ten minutes for one customer creates a `HIGH` alert.

## Verification

```bash
mvn test
docker compose config
```

`mvn test` requires Docker because account, money-core, and fraud integration tests use PostgreSQL Testcontainers. If Docker Desktop is not running, Testcontainers fails before the database tests start.

## Known Portfolio Tradeoffs

- Refresh tokens are signed and rotated, but not yet persisted or revoked server-side.
- Kafka publishing is direct from service methods; a transactional outbox would be the production hardening step.
- Fraud thresholds are configuration-backed but not analyst-editable at runtime.
- Secrets in Compose are development defaults.
