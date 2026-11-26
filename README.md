# Nexavory

Nexavory is a full-stack fintech simulation platform for personal finance, currency exchange, virtual payments and cryptocurrency trading.

## Features

- JWT authentication and rate limiting
- Multi-currency wallets (USD, EUR, UAH)
- Deposits and money transfers
- Currency exchange using NBU API
- Cryptocurrency market data using CoinGecko API
- Simulated crypto trading and portfolio analytics
- Automated limit orders and price alerts
- Virtual cards with spending limits and freeze controls
- QR payment requests
- Stripe Sandbox integration
- Transaction history and notifications
- Dark and light themes

## Tech Stack

### Backend
- Java
- Spring Boot
- Spring Security
- Spring Data JPA
- PostgreSQL
- Flyway
- Maven
- Docker
- Swagger / OpenAPI

### Frontend
- React
- TypeScript
- Vite
- CSS

## Testing and Security

- 31 passing automated tests (verified locally)
- Unit and integration testing
- Concurrency testing
- Idempotent deposits and transfers
- JWT authentication
- Authentication rate limiting
- Wallet ownership validation

## Project Structure

- `backend/` - Spring Boot REST API
- `frontend/` - React web application

## Getting Started

See the [Backend documentation](backend/README.md)
and [Frontend documentation](frontend/README.md)
for local setup instructions.

## Disclaimer

Nexavory is an educational portfolio project.
All financial operations are simulated.
No real money is processed.
