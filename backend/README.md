# Nexavory — Personal Finance & Trading Simulator

A Java/Spring Boot REST API for a simulated personal-finance workspace. Nexavory is an educational portfolio project: all balances, trades and virtual cards are fictional. Stripe integration creates test Payment Intents only; it does not charge money or credit wallets.

## Features

- Registration, BCrypt password hashing, short-lived JWT access tokens and rotating hashed refresh tokens.
- USD, EUR and UAH wallets, simulated deposits, transfers and paginated history.
- PostgreSQL-backed idempotency for deposits, transfers and card payments; single-use QR payment requests.
- Currency conversion with NBU rates and simulated crypto trading with CoinGecko quotes, portfolio valuation and P&L.
- Limit orders and price alerts checked periodically, virtual cards with daily limits and freeze/unfreeze, notifications and dashboard.
- REST API documented with Swagger/OpenAPI; database migrations managed by Flyway.

## Stack & architecture

Java 21, Spring Boot 4.2.0 (project POM), Spring Security, Spring Data JPA, JdbcTemplate, PostgreSQL, Flyway, Maven, JUnit 5 and Docker. The separate React/TypeScript/Vite frontend communicates over JSON/HTTP. The API separates controllers, services and repositories; money calculations use BigDecimal. Wallet mutations use database transactions and pessimistic wallet locks. Migrations V1–V5 are preserved.

## Local setup (Windows)

1. Install Java 21 and PostgreSQL, and create `nexavory` and a separate `nexavory_test` database.
2. Set `DB_PASSWORD` and `JWT_SECRET` in the environment (or Windows user environment variables). `JWT_SECRET` must be Base64-encoded random bytes, at least 32 bytes. Never commit credentials. `DB_USER` defaults to `postgres`. `DB_URL` defaults to `jdbc:postgresql://localhost:5432/nexavory`.
3. Optionally set `COINGECKO_API_KEY` (demo API key) and `STRIPE_TEST_KEY` (Stripe test key only).
4. Run `powershell -ExecutionPolicy Bypass -File .\start.ps1` from the project root. Flyway applies pending migrations. Back up existing databases before updating.
5. Open http://localhost:8080/swagger-ui/index.html. Register or log in and authorize using the access token. The separate frontend uses `npm install` and `npm run dev` in its directory.

Generate a local JWT secret in PowerShell with `[Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))` (PowerShell 7), or use an equivalent secure random generator. Do not reuse the test-only key from test classes.

## Tests

Run `./mvnw test` (Windows: `.\mvnw.cmd test`) for the default suite. To include PostgreSQL integration tests, create `nexavory_test` and run `powershell -ExecutionPolicy Bypass -File .\test.ps1`. All DB integration tests explicitly target the separate local test database. Never use a production database for tests.

The previous 27 tests passed on the developer’s Windows machine. Four additional unit tests cover authentication rate limiting. Expected total: 31 with DB tests enabled; verify the actual Maven output. Concurrent tests commit independent transactions and clean up their own fixtures.

## Selected endpoints

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Authentication |
| POST | `/api/auth/refresh`, `/api/auth/logout` | Token lifecycle |
| GET / POST | `/api/wallets` | List/create wallets |
| POST | `/api/wallets/deposit` | Simulated deposit |
| POST | `/api/transfers` | Wallet transfer |
| GET | `/api/transactions` | Wallet history |
| GET | `/api/market/prices` | Market quotes |
| POST | `/api/trading/buy`, `/api/trading/sell` | Simulated trading |
| GET | `/api/portfolio` | Holdings valuation |
| POST | `/api/exchange` | Currency exchange |
| POST | `/api/trading/orders`, `/api/alerts` | Automation |
| GET / POST | `/api/cards` | Demo cards |
| POST | `/api/cards/{id}/payments` | Demo payment |
| POST | `/api/qr/{id}/pay` | QR request payment |
| POST | `/api/payments/stripe/intent` | Test Payment Intent |
| GET | `/api/dashboard`, `/api/notifications` | Workspace data |

Deposit body: `{"walletId":"<uuid>","amount":50,"requestId":"<uuid>"}`. Transfer body: `{"fromWalletId":"<uuid>","toWalletId":"<uuid>","amount":20,"requestId":"<uuid>"}`. Reuse the same request ID for retries of the same logical operation; create a new ID for a new operation. Conflicting parameters for an existing ID return HTTP 409.

## Docker & deployment

Set environment variables as in `.env.example`, then run `docker compose up --build`. The local compose configuration binds the API to localhost. For separate frontend hosting, set `CORS_ALLOWED_ORIGINS` to the exact HTTPS frontend origin(s), comma-separated without trailing slashes. Configure the frontend API base URL separately. Use HTTPS, a managed PostgreSQL instance, deployment-specific secrets and ingress rate limiting for authentication and public endpoints. Disable Swagger in public deployments if desired using `SPRINGDOC_SWAGGER_UI_ENABLED=false` and `SPRINGDOC_API_DOCS_ENABLED=false`. Do not expose the database publicly. Docker and deployment are not runtime-verified in this revision.

## Scope and limitations

This is not a production financial service. Exchange and market trade requests do not yet have server-side idempotency keys. Orders do not reserve funds; they execute at observed quotes, not guaranteed exchange prices. Price alerts are one-shot and checked on a scheduler (default five minutes). Market data can be delayed or unavailable. No real cards, custody, payment settlement, KYC or regulatory compliance are implemented. Authentication POST endpoints have a bounded in-memory fixed-window limiter (login 10/min, register 5/min, refresh 30/min per remote IP and endpoint; HTTP 429). It is single-instance only, counts successes and failures, and ignores forwarded IP headers. Behind a reverse proxy, clients may share its address; configure trusted ingress rate limiting and proxy handling before deployment. Distributed limits, account-based throttling, broader API limits and security monitoring remain deployment requirements. JWT logout revokes the refresh token, not an already issued access token. See `docs/DEVELOPMENT_HISTORY.md` for earlier development notes (historical, not current setup instructions).

Market data: [CoinGecko](https://www.coingecko.com/) and [National Bank of Ukraine](https://bank.gov.ua/).
