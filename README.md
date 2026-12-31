# PayLedger
A small payments ledger in Java 21: REST API, web page, idempotent and thread-safe transfers, and simple review rules.

## Run (JDK 21)
    javac -d out src/*.java test/*.java
    java -cp out LedgerTest
    java -cp out Server        # http://127.0.0.1:8080

## Design decisions
- Money is a long in paise, to avoid rounding errors.
- An idempotency key makes retries safe.
- Transfers are synchronized: simple and correct, but one at a time.

## Limitations
Data is in memory, there is no authentication, and the review rules are illustrative, not a fraud model.
The web page is a demo and does not keep its retry key across reloads.

## AI-tool use
The first version was written with an AI assistant.
