# Ledger Wallet API

A portfolio-scale wallet and transfer API focused on ledger correctness, safe retries, and payment webhook verification. It uses Java 25, Spring Boot, PostgreSQL, and Flyway.

Open `http://localhost:8080/` for the plain-language dashboard. It includes sample NGN wallets, a transfer demo, API/database status, a signed webhook simulation, role checks, rate-limit check, and an admin audit viewer. Swagger's technical API reference remains at `/swagger-ui/index.html`.

## Implemented

- Transfers run in one database transaction. Each transfer writes two ledger rows whose signed amounts sum to zero. Wallet rows are locked in UUID order, and the debit has a balance guard to prevent overdrafts.
- `Idempotency-Key` is unique in PostgreSQL. Repeating a key with the same transfer returns the original result; reusing it for different details is rejected. A collision racing an in-flight request returns `409` and can be retried.
- Basic authentication has `CUSTOMER` and `ADMIN` roles; admin-only ledger health and audit routes are under `/api/v1/admin`. Credentials are configured through environment variables. A per-process in-memory limiter caps requests at 120 per client per minute.
- Webhooks verify an HMAC-SHA256 signature over the raw request body and persist provider event IDs uniquely to deduplicate deliveries. `WEBHOOK_SECRET` must be set outside local development.
- Flyway owns the schema; Hibernate validates it. Swagger UI is at `/swagger-ui/index.html` and OpenAPI JSON at `/v3/api-docs`.
- PostgreSQL Testcontainers integration coverage exercises double-entry transfers, idempotency, customer/admin permissions, audit visibility, rate limiting, and OpenAPI availability.

## Run locally

Requirements: Java 25, Maven, Docker Compose.

```sh
docker compose up -d postgres
mvn spring-boot:run
```

Local demo credentials are `demo` / `change-me`; set `WALLET_API_USER` and `WALLET_API_PASSWORD` before exposing the service. For deployment also set `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `WEBHOOK_SECRET`. Demo credentials and local database defaults are not production secrets.

The first successful startup applies Flyway migrations, including two sample wallets with starting balances. The dashboard transfer form uses the local demo credentials and seeded wallets. Successful transfer balances update in the current page session; refresh reloads the seeded display values because this demo does not include a wallet-read endpoint.

Create two wallets directly in the local database for a demo; the API intentionally does not expose unrestricted wallet funding or account provisioning. Use the UUIDs in a request:

```sh
curl -u demo:change-me -X POST http://localhost:8080/api/v1/transfers \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-transfer-001' \
  -d '{"fromWallet":"<source-uuid>","toWallet":"<destination-uuid>","amount":"10.00"}'
```

## Integration test

Docker must be available to Testcontainers:

```sh
mvn test
```

## Load test

Seed a funded source wallet and destination wallet, then run the app. With k6 installed, set `FROM_WALLET` and `TO_WALLET` to those UUIDs and run:

```sh
k6 run load-test.js
```

The script targets 2 requests/second for 30 seconds, staying below the default 120-requests-per-minute client limit. k6 prints actual request rate, throughput, failure rate, and latency percentiles after the run. No benchmark measurements are claimed until you run it on your machine.

## Scope

This is a simulation, not a production banking ledger or a live Paystack/Flutterwave integration. It has no settlement, reconciliation, customer onboarding, balance funding, distributed rate limiting, key rotation, or operational alerting. The limiter is per-process and the webhook signature is a generic simulation. Production use needs an external identity provider, secrets management, provider-specific signature rules, review, and reconciliation controls.
