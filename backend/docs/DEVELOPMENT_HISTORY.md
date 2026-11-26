# Nexavory — Digital Wallet & Trading Platform

Java 21 / Spring Boot / PostgreSQL / Flyway. Educational simulation only. No real funds or blockchain keys.

## Local setup (Windows / IntelliJ)

1. Open this folder as a Maven project; select JDK 21 and reload Maven.
2. Use the existing local `nexavory` database (do not recreate it), PostgreSQL port 5432, user `postgres`.
3. Generate a JWT secret in PowerShell:
   ```powershell
   $bytes = New-Object byte[] 32
   $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($bytes)
   [Convert]::ToBase64String($bytes)
   $rng.Dispose()
   ```
4. In IntelliJ Run > Edit Configurations > NexavoryApplication > Environment variables set `DB_PASSWORD` (your PostgreSQL password) and `JWT_SECRET` (generated value). Do not commit these values. Optional: DB_URL, DB_USER, PORT.
5. Run NexavoryApplication. Flyway creates the tables; Hibernate validates the schema.
6. Open http://localhost:8080/actuator/health and http://localhost:8080/swagger-ui/index.html .

Alternative PowerShell run: set `$env:DB_PASSWORD` and `$env:JWT_SECRET` in your terminal then ` .\mvnw.cmd spring-boot:run`.

## API smoke test in Swagger

- POST /api/auth/register with `{"email":"alice@example.com","password":"ExamplePass123"}`. Copy accessToken, use Swagger Authorize (paste token without Bearer prefix).
- POST /api/wallets with `{"currency":"USD"}`. Copy wallet id.
- POST /api/wallets/deposit with `{"walletId":"<alice-id>","amount":100.00}`. Simulation only.
- Register a second user with another email, authorize as second user, create another USD wallet. Copy its ID.
- Authorize again as Alice. POST /api/transfers with `{"fromWalletId":"<alice-id>","toWalletId":"<second-id>","amount":25.00}`.
- GET /api/wallets should show Alice's balance 75.00. GET /api/transactions shows history.
- POST /api/auth/refresh with `{"refreshToken":"<refresh token>"}` returns new tokens; old refresh token becomes invalid. POST /api/auth/logout revokes the supplied refresh token; existing access JWT expires within 15 minutes.

## Tests

` .\mvnw.cmd test` runs wallet and trading math unit tests without a database. Integration tests and concurrency tests are still needed.

## Docker (optional, separate DB)

Copy `.env.example` to `.env`, set strong values (generate JWT secret as above), run `docker compose up --build`. Uses separate PostgreSQL container and volume. Does not use the local pgAdmin database.

## Design

Feature packages: auth, security, user, wallet, transaction, common, market, trading. Wallet balances use BigDecimal and PostgreSQL numeric; transfers lock both wallets in deterministic order and run within one DB transaction. Refresh tokens are random, hashed in DB, rotated atomically. API validates ownership and currency; histories scoped to authenticated user.

## Limits / next steps

This is an MVP scaffold, not production banking software. Build and tests have not been executed successfully in the generation environment (Maven unavailable and download blocked). Original Spring Boot 4.2.0 retained; Maven wrapper pinned to 3.9.11; springdoc 3.0.1 compatibility needs verification. No frontend, real payments, application-level rate limiting, 2FA, double-entry ledger, idempotency keys, or automated integration tests yet. Demo deposits are intentionally unrestricted per user except per-operation amount limit. Do not expose publicly until security review and integration tests. Never use real money or credentials.


## v0.2 — Crypto market and simulated trading

Keep your existing PostgreSQL database. V1 is unchanged; Flyway adds V2__crypto_trading.sql on startup. Back up your database before migrating. Do not run clean or drop the database.

Set COINGECKO_API_KEY to your active **Demo** API key in the same PowerShell session as DB_PASSWORD and JWT_SECRET. Never commit or screenshot these secrets. If exposed, revoke and replace them. To enter secrets without displaying them in Windows PowerShell:

```powershell
$env:COINGECKO_API_KEY = [System.Net.NetworkCredential]::new('', (Read-Host 'CoinGecko API key' -AsSecureString)).Password
```

Start with `.\mvnw.cmd clean test`, then `.\mvnw.cmd spring-boot:run`. If using a new terminal, set DB_PASSWORD and JWT_SECRET again too. When rotating the JWT secret, old access tokens are invalid; log in again. Before trying new endpoints, authorize Swagger with the raw access token (no quotes or Bearer prefix).

| Method | Path | Purpose |
|---|---|---|
| GET | /api/market/prices | Six supported coins, USD quote, 24h % change, cap, logo and timestamp |
| GET | /api/market/chart/bitcoin?days=7 | Historical price series; days=1,7,30; timestamps in milliseconds |
| POST | /api/trading/buy | Buy a supported coin using simulated USD |
| POST | /api/trading/sell | Sell a held quantity for simulated USD |
| GET | /api/trading/positions | Crypto holdings without a market API call |
| GET | /api/trading/history?page=0&size=20 | Paginated trade history (separate from transfer history) |
| GET | /api/portfolio | Crypto positions, valuation and unrealized P&L in USD (excludes cash) |

Supported CoinGecko IDs: bitcoin, ethereum, solana, binancecoin, ripple, dogecoin.

### Smoke test

1. Login and authorize. GET /api/wallets to obtain the USD wallet UUID. Create and fund one if necessary.
2. GET /api/market/prices; verify real quote fields. GET /api/market/chart/bitcoin?days=7.
3. POST /api/trading/buy with `{"walletId":"<your USD wallet UUID>","coinId":"bitcoin","usdAmount":100}`. Check USD decreases by 100 and positions show BTC quantity.
4. GET /api/portfolio and /api/trading/history. POST /api/trading/sell with `{"walletId":"<your USD wallet UUID>","coinId":"bitcoin","quantity":0.0001}` (only if that quantity is held). Verify USD increases, quantity decreases and history contains SELL.
5. Test insufficient cash, excessive sale quantity, another user's wallet, and failed market calls. Verify balances/positions remain unchanged. Verify earlier transfer tests again.

### Implementation notes

CoinGecko Demo API uses the `x-cg-demo-api-key` HTTP header; never sends the key to the frontend. Market quotes cache for 120 seconds, chart data for 600 seconds, with a cooldown for HTTP 429. This is per-process in-memory caching, not Redis; API quotas still apply. Quotes older than 10 minutes are rejected for trading. Errors from the provider yield 503, not fabricated prices. Trading uses the cached provider quote, not exchange execution prices; no slippage/fees/order book. USD-only market orders, no limit orders. Cash changes, position upsert and trade history are intended to share the existing JPA transaction and PostgreSQL connection; the existing USD wallet row lock serializes changes. Quantities use 8 decimal places and round down, sale proceeds round down to cents; tiny sales below one cent are rejected. Cost basis uses weighted average; realized P&L is stored on sales, portfolio shows unrealized P&L. Crypto positions are simulated internal balances, not on-chain wallets. Market API and transaction concurrency require live integration testing. Existing V1 checksum preserved. New code was not compiled in the generation environment because Maven download failed; unit tests supplied but not executed there.

Market data attribution: CoinGecko (https://www.coingecko.com/). See https://docs.coingecko.com/ for API terms and limits.

## v0.3 — FX, limit orders and notifications

Existing V1/V2 migrations are unchanged. Back up PostgreSQL before running V3. All operations remain simulated.

- GET `/api/exchange/rates`: NBU official daily UAH-per-unit rates (not intraday bank quotes); no additional key. Cached 15 minutes; unavailable data returns 503.
- POST `/api/exchange`: create both wallets first; body `{"fromWalletId":"UUID","toWalletId":"UUID","amount":10}`. Both wallets must belong to caller. Received amount rounded down to cents. Separate history at GET `/api/exchange/history`.
- POST `/api/trading/orders`: body `{"walletId":"USD wallet UUID","coinId":"bitcoin","side":"BUY","amount":10,"targetPrice":60000}`. BUY amount is USD; SELL amount is coin quantity. GET same path lists orders; DELETE `/api/trading/orders/{id}` cancels OPEN order.
- Orders do not reserve funds. They fill at observed quote (not guaranteed exact target), or are rejected if insufficient funds/invalid trade at execution. Scheduler checks every 5 minutes while backend runs; no continuous exchange feed. Transactions lock order rows and wallet; trade and order update commit together.
- POST `/api/alerts`: `{"coinId":"bitcoin","direction":"ABOVE","targetPrice":50000}`. GET `/api/alerts`, DELETE `/api/alerts/{id}`. Alerts are one-shot and use inclusive thresholds, not crossing detection.
- GET `/api/notifications`: in-app notices for deposits, transfers, trades, exchange, filled/rejected orders and alerts; POST `/api/notifications/{id}/read`. No email/push. List endpoints return latest 100.
- Run `mvnw.cmd clean test` before startup. Five additional deterministic unit tests cover price thresholds and exchange arithmetic; database concurrency and upstream integration still need tests. Configure DB_PASSWORD, JWT_SECRET and COINGECKO_API_KEY as before. Never commit credentials.

## v0.4 — Demo cards, QR requests, analytics and Stripe test intents

All funds remain simulated. V4 adds three tables; V1–V3 are unchanged. Back up the database before starting. Cards have a display suffix only (no PAN/CVV, no real card network). Daily limits use UTC and are in the linked wallet currency. Payment history is separate from wallet transfer history. Reusing the same requestId with the same card payment returns the original receipt; differing details return 409. QR requests expire after 15 minutes and are payable only once, using a matching-currency wallet. The QR payload is an application-specific token; scanning/confirmation UI is not included yet. Treat QR request IDs as shareable payment links.

| Method | Path | Example body |
|---|---|---|
| POST | /api/cards | {"walletId":"<your wallet UUID>","label":"Everyday","dailyLimit":100} |
| GET | /api/cards | |
| PATCH | /api/cards/{id} | {"frozen":true,"dailyLimit":100} |
| POST | /api/cards/{id}/payments | {"requestId":"<new UUID>","merchant":"Demo cafe","category":"Food","amount":15} |
| GET | /api/cards/payments | |
| POST | /api/qr | {"walletId":"<recipient wallet UUID>","amount":25} |
| GET | /api/qr/{id} | |
| GET | /api/qr/{id}/image | SVG QR (authenticated) |
| POST | /api/qr/{id}/pay | {"fromWalletId":"<payer wallet UUID>"} |
| GET | /api/dashboard | balances, crypto quantities, unread count, 30-day deposits, external transfers and simulated card spending by currency/category |
| POST | /api/payments/stripe/intent | {"requestId":"<new UUID>","amount":10} |

Dashboard excludes FX and crypto trading from income/spending and does not combine different currencies. It is a read model, not a formal accounting statement. Stripe intent creation is optional; set STRIPE_TEST_KEY to an `sk_test_` key only. No live keys, wallet credits, webhook handling or payment confirmation are implemented. The returned clientSecret is sensitive; do not share or log it. Without the key, the Stripe endpoint returns 503 and the rest of the app works normally.

Run `./mvnw test` (Windows: `.\mvnw.cmd clean test`). There are 16 unit tests and two opt-in database tests. To run the latter, create a separate local database `nexavory_test`, set DB_PASSWORD and optionally DB_USER, then in PowerShell set `$env:RUN_DB_TESTS = 'true'` and run `.\mvnw.cmd test`. Never point tests at your main database. The database tests are transactional and roll back their test data; Flyway creates the schema in the test database. The new code and external Stripe call still need runtime verification.
