# Nexavory — Fintech Simulation Platform

![Java](https://img.shields.io/badge/Java-Backend-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-Backend-6DB33F)
![React](https://img.shields.io/badge/React-Frontend-61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1)
![Docker](https://img.shields.io/badge/Docker-2496ED)
![Tests](https://img.shields.io/badge/Tests-31%20passed-brightgreen)
![Status](https://img.shields.io/badge/Status-Deployed-brightgreen)

## Live Demo

- **Website:** https://nexavory.vercel.app/
- **Swagger API:** https://nexavory-backend.onrender.com/swagger-ui/index.html
- **Backend Health:** https://nexavory-backend.onrender.com/actuator/health

Create a free demo account to explore the platform.

The backend is hosted on a free Render instance.
The first request after inactivity may take longer.

## About

Nexavory is a full-stack fintech simulation platform
designed to demonstrate backend engineering, financial
transaction processing, secure authentication,
database management and modern frontend development.

The application combines digital banking, cryptocurrency
trading and personal finance in a single workspace.

## Key Features

### Digital Banking

- Multi-currency wallets: USD, EUR and UAH
- Simulated deposits and money transfers
- Currency exchange
- Transaction history
- Balance management

### Cryptocurrency Trading

- Market data integration with CoinGecko
- Cryptocurrency price charts
- Simulated buying and selling
- Portfolio valuation
- Realized and unrealized profit/loss
- Automated limit orders
- Price alerts

### Virtual Payments

- Virtual card creation
- Daily spending limits
- Card freezing and unfreezing
- Simulated merchant payments
- QR payment requests
- Stripe Sandbox PaymentIntent integration

### User Experience

- Personal finance dashboard
- Account profile
- Notifications
- Activity history
- Dark and light themes
- Collapsible navigation sidebar

## Technology Stack

| Backend | Frontend | Infrastructure |
| --- | --- | --- |
| Java | React | Docker |
| Spring Boot | TypeScript | Render |
| Spring Security | Vite | Vercel |
| Spring Data JPA | CSS | Neon |
| Hibernate | REST API integration | GitHub |
| PostgreSQL | | |
| Flyway | | |
| Maven | | |
| Swagger / OpenAPI | | |
| JUnit | | |

## System Architecture

```mermaid
flowchart TD
    U[User] --> F[React Frontend - Vercel]
    F --> P[Vercel API Proxy]
    P --> B[Spring Boot Backend - Render]
    B --> D[(PostgreSQL - Neon)]
    B --> C[CoinGecko API]
    B --> N[NBU Exchange Rates API]
    B --> S[Stripe Sandbox]
```

## Backend Engineering

The backend demonstrates several important
software engineering concepts:

- RESTful API design
- Modular application architecture
- Transaction management
- Database migrations with Flyway
- Financial calculations using BigDecimal
- Concurrent transaction handling
- Idempotent financial operations
- Input validation
- Centralized exception handling
- External API integration
- Paginated transaction history

## Security

- JWT access and refresh tokens
- Authentication rate limiting
- Wallet ownership validation
- Protection against duplicate deposit and transfer requests
- Transaction consistency checks
- Card spending limit enforcement
- Environment-based secret management

## Automated Testing

The latest verified local test run:

| Metric | Result |
| --- | --- |
| Tests executed | 31 |
| Passed | 31 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build status | SUCCESS |

Test coverage includes:

- Wallet operations
- Transaction idempotency
- Concurrent wallet operations
- Payment database integration
- Authentication rate limiting
- Card spending limits
- Trading calculations
- QR image generation
- Automated trading logic

## Project Structure

```text
Nexavory/
├── backend/
│   ├── src/
│   │   ├── main/
│   │   └── test/
│   ├── docs/
│   ├── Dockerfile
│   ├── compose.yaml
│   └── pom.xml
├── frontend/
│   ├── src/
│   ├── package.json
│   ├── vite.config.ts
│   └── vercel.json
├── .gitignore
└── README.md
```

## Running Locally

Clone the repository:

```bash
git clone https://github.com/vitaliilet/Nexavory.git
cd Nexavory
```

### Backend

Configure PostgreSQL and the required environment variables.

See the [Backend README](backend/README.md)
for detailed setup instructions.

### Frontend

```bash
cd frontend
npm install
npm run dev
```

See the [Frontend README](frontend/README.md)
for additional configuration details.

## Deployment

| Component | Hosting |
| --- | --- |
| Frontend | Vercel |
| Backend | Render |
| Database | Neon PostgreSQL |
| Source code | GitHub |

## Disclaimer

Nexavory is an educational software engineering
and portfolio project.

It is not a real bank, cryptocurrency exchange
or financial service.

All financial transactions are simulated.
Stripe integration uses test mode only.

## Author

Developed as a full-stack Java portfolio project.

GitHub: https://github.com/vitaliilet
