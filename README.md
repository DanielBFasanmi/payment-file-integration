# Payment File Integration (Apache Camel ESB Demo)

An enterprise integration app built with **Apache Camel 4** and **Spring Boot 3.5**, implementing a workflow found in virtually every bank and treasury back office: batch payment files arrive as CSV, must be validated and transformed, and routed to a downstream payment system — with bad records quarantined for investigation rather than silently dropped or crashing the batch.

```
                        ┌──────────────────────────────┐
   CSV file lands in    │        Camel Routes          │
   data/inbox/          │                              │
        │               │  ┌────────┐   ┌───────────┐  │      valid       ┌────────────────┐
        └──────────────▶│  │ Split  │──▶│ Validate  │──┼─────────────────▶│  Payment API   │
                        │  └────────┘   └───────────┘  │  (JSON over HTTP)│  (mock, local) │
                        │                     │        │                  └────────────────┘
                        │                     │invalid │
                        │                     ▼        │
                        │           data/rejected/     │
                        │        (JSON + error reason) │
                        └──────────────────────────────┘
```

## Enterprise Integration Patterns demonstrated

| Pattern | Where |
|---|---|
| **Polling Consumer** | File component watching `data/inbox` |
| **Splitter** | Each CSV row becomes its own message |
| **Message Translator** | CSV row → `PaymentRecord` → JSON |
| **Content-Based Router** | Valid records → API; invalid → rejected folder |
| **Dead Letter Channel** | Unexpected failures land in `data/rejected` after retries |
| **Idempotent file handling** | Processed files moved to dated `data/processed/` folders |

## Validation rules

Each record must have:
- A non-empty payment reference and beneficiary name
- A beneficiary account of exactly 10 digits
- A positive, numeric amount
- A supported currency (`NGN`, `USD`, `EUR`, `GBP`)

Invalid records are **tagged, not discarded** — they're written to `data/rejected/` as JSON including the exact validation failure, preserving full traceability back to the source file.

## Tech stack

- Java 21, Spring Boot 3.5
- Apache Camel 4.8 (`camel-file`, `camel-csv`, `camel-jackson`, `camel-http`)
- JUnit 5 + AssertJ for tests
- Lombok

## Running it

```bash
./mvnw spring-boot:run
```

Then drop the sample file into the inbox:

```bash
cp sample-files/payments-sample.csv data/inbox/
```

Watch the logs. Within a couple of seconds you'll see:
- 3 valid payments delivered to the mock payment API (`PAY-2026-001`, `002`, `006`)
- 3 rejected records written to `data/rejected/` with reasons:
  - `PAY-2026-003` — account number not 10 digits
  - `PAY-2026-004` — negative amount
  - `PAY-2026-005` — unsupported currency (ZWL)
- The original file moved to `data/processed/<yyyyMMdd>/`

The mock downstream payment API is part of this app (port `8090`) so the demo is fully self-contained — in a real deployment, `app.payment-api.endpoint` in `application.yml` would point at the actual core system.

## Running tests

```bash
./mvnw test
```

Tests cover the validation processor: happy path, column-count errors, account format, amount parsing, negative amounts, and currency support.

## Design notes

- **Validation tags rather than throws.** A single bad row in a 10,000-row file must not kill the batch. Records carry their own `validationError`, and the router decides their fate — the batch always completes.
- **Config over code.** Directories and the downstream endpoint are externalized in `application.yml`, so pointing this at real systems is a config change, not a code change.
- **Traceability.** Every record remembers its source file; rejected records include the reason and a timestamped filename.

## Notes

This is a portfolio project demonstrating Apache Camel and enterprise integration patterns — it is not connected to any employer system or proprietary business logic.
