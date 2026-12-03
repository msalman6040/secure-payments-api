# Secure Payments API

[![CI](https://github.com/msalman6040/secure-payments-api/actions/workflows/ci.yml/badge.svg)](https://github.com/msalman6040/secure-payments-api/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Spring Boot 3.3](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)

A wallet and payments backend built the way real money-movement systems are built: a **double-entry ledger**, **idempotent** payment requests, **pessimistic locking** so concurrent transfers can't overdraw an account, **JWT** auth with roles, and a **reconciliation** endpoint that proves the books balance.

## Highlights

| Concern | How it's handled |
|---|---|
| Correct balances | Every movement is a journal entry whose debits equal its credits. A balance is credits minus debits, and the sum of all balances is always 0. |
| Double charges | Every POST takes an `Idempotency-Key` header. A retry with the same key and body replays the original response. The same key with a different body is rejected with 422. |
| Race conditions | The accounts in a transfer are locked with `SELECT … FOR UPDATE` in ID order, so there are no deadlocks and no lost updates. A test fires 20 parallel $10 transfers at a $100 wallet and checks that no more than 10 succeed and that the final balance matches exactly. |
| Money math | `BigDecimal`, scale 2. Amounts with fractional cents, zero or negative amounts, and amounts above the $25,000 limit are rejected. |
| Auth | Stateless JWT (HS256, 30-minute TTL) with BCrypt(12) password hashing. Logins take the same time whether the email exists or not, and `ROLE_USER` and `ROLE_ADMIN` are enforced. |
| Auditability | Ledger lines are append-only and record each account's balance after the line. Users get a full statement. |
| Ops | Docker multi-stage image (non-root), docker-compose with Postgres, Actuator health, OpenAPI/Swagger UI, GitHub Actions CI. |

## Architecture

```
AuthController ─► AuthService ─► AppUser + wallet Account
WalletController ─► PaymentService ─┬─► IdempotencyRecord (replay / conflict)
                                    └─► LedgerService.post()  (@Transactional MANDATORY)
                                          ├─ JournalValidator (balanced, ≥2 lines, cents)
                                          ├─ lock accounts in ID order (PESSIMISTIC_WRITE)
                                          └─ apply deltas, write JournalEntry + LedgerLines
AdminController ─► ReconciliationService (ledger vs stored balances, unbalanced journals)
```

System accounts `SYS-FUNDING` and `SYS-PAYOUTS` are the other side of deposits and withdrawals, so money never appears from nowhere.

## API

| Method | Path | Auth | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | public | Create a user and wallet; returns a JWT |
| POST | `/api/auth/login` | public | Returns a JWT |
| GET | `/api/me` | user | Profile, account number, balance |
| GET | `/api/wallet/transactions` | user | Ledger lines, newest first |
| POST | `/api/payments/deposit` | user | Fund the wallet *(Idempotency-Key)* |
| POST | `/api/payments/transfer` | user | Pay another wallet by account number *(Idempotency-Key)* |
| POST | `/api/payments/withdraw` | user | Pay out *(Idempotency-Key)* |
| GET | `/api/admin/reconciliation` | admin | Proves the ledger balances |

Swagger UI: `http://localhost:8080/swagger-ui.html`

## Run it

**Local (H2, zero setup):**
```bash
mvn spring-boot:run
```

**With Postgres:**
```bash
cp .env.example .env        # set JWT_SECRET and the admin password
docker compose up --build
```

**Try it:**
```bash
TOKEN=$(curl -s localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"fullName":"Ana Lee","email":"ana@example.com","password":"CorrectHorse9"}' | jq -r .accessToken)

curl -s localhost:8080/api/payments/deposit -H "Authorization: Bearer $TOKEN" \
  -H 'Idempotency-Key: dep-0001-ana' -H 'Content-Type: application/json' \
  -d '{"amount":"250.00","description":"Paycheck"}'
```

Send that deposit twice and you'll get the same response and only one deposit.

## Tests

```bash
mvn verify
```

- `JournalValidatorTest`: unbalanced, single-line and fractional-cent journals are rejected, and the request hash keeps field boundaries apart.
- `PaymentAmountTest`: amounts are normalized to cents and limits are enforced.
- `PaymentsApiIntegrationTest` (full Spring context) covers:
  - registration and login
  - auth rules
  - idempotent replay and key conflict
  - insufficient funds
  - **20 concurrent transfers**
  - admin-only reconciliation that checks the sum of all balances is 0

## Tech

Java 17 · Spring Boot 3.3 · Spring Security + OAuth2 Resource Server (JWT) · Spring Data JPA / Hibernate · Bean Validation · PostgreSQL 16 / H2 · springdoc-openapi · Docker · GitHub Actions

---
Built by **Muhammad Salman**, [github.com/msalman6040](https://github.com/msalman6040)
