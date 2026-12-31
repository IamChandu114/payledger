# PayLedger

**A small payments ledger in plain Java 21, built around one question: what stops money from moving twice, or vanishing?**

[![tests](https://github.com/IamChandu114/payledger/actions/workflows/tests.yml/badge.svg)](https://github.com/IamChandu114/payledger/actions/workflows/tests.yml)

REST API, web page and tests, using only the JDK. A learning project, **not production software**.

## Guarantees and how they work

| Problem | Approach |
|---|---|
| A client retries a payment | **Idempotency key**: the same request returns the original transfer |
| A key is reused for a different payment | Refused |
| Two payments spend the same balance | `transfer` is **synchronized**: check and update happen as one step |
| Floating-point rounding errors | Money is a `long` in **paise** |
| Overdraft, negative amount, self-transfer | Refused before any balance changes |

## Architecture

```mermaid
flowchart LR
  UI[web/index.html] -->|HTTP| S[Server.java]
  C[API client] -->|HTTP| S
  S --> L[Ledger.java]
  L --> B[(Balances)]
  L --> H[(Transfer history)]
  L --> K[(Idempotency keys)]
```

## Quick start
Needs JDK 21. Run from the repository root.

```bash
javac -d out src/*.java test/*.java
java -cp out LedgerTest     # tests
java -cp out Server         # http://127.0.0.1:8080
```

## API
Request bodies are form-encoded. Amounts are in paise.

| Method | Path | Fields | Success |
|---|---|---|---|
| POST | `/api/accounts` | `name`, `amount` | 201 |
| GET | `/api/accounts` | | 200 |
| POST | `/api/transfers` | `key`, `from`, `to`, `amount` | 201 |
| GET | `/api/transfers` | | 200 |

Errors: `400` invalid request, `404` unknown route, `409` transfer refused, such as insufficient funds.

```bash
curl -d "name=asha&amount=100000" http://127.0.0.1:8080/api/accounts
curl -d "name=ravi&amount=0" http://127.0.0.1:8080/api/accounts
curl -d "key=order-1&from=asha&to=ravi&amount=2500" http://127.0.0.1:8080/api/transfers
```

On Windows PowerShell, use `curl.exe`.

## Review flags
A transfer is marked for review, not blocked, when:
- the amount is at least 50,000 rupees, or
- the sender already made 3 or more of the last 10 transfers.

These are illustrative rules, **not a fraud model**.

## Tests
`LedgerTest` runs 10 checks without a test framework, including 500 concurrent transfer attempts against a balance that allows exactly 100, plus API creation and input validation.

## Trade-offs and limitations
- **One lock** is simple and correct in a single process, but transfers run one at a time.
- **In memory:** data is lost on restart.
- **No authentication or CSRF protection:** it listens on `127.0.0.1` only.
- Not double-entry accounting: it stores balances and a transfer history.
- The web page does not keep its retry key across reloads.

## Future work
- Persist to MySQL with database transactions and a unique idempotency key.
- Move to Spring Boot and add authentication.
- Add JUnit tests for every API error path.

## AI-tool use
The first version of the code and this README were written with an AI assistant.
