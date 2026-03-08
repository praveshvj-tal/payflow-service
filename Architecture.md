# Architecture

## Overview
PayFlow is a Spring Boot (Java 21) backend that integrates directly with the **Authorize.Net Sandbox API** (via the official `anet-java-sdk`) to process payments.

### Key Components
- **Controllers**: REST endpoints for auth + payment flows.
- **Service layer**: Enforces valid payment state transitions and orchestrates gateway calls + persistence.
- **Gateway adapter**: `AuthorizeNetGatewayClientImpl` wraps Authorize.Net SDK calls.
- **Persistence**: PostgreSQL (Docker) via Spring Data JPA.
- **Security**: Stateless JWT auth using Spring Security.

## Payment Flows Implemented
- **Purchase**: Authorize + capture in one call (`AUTH_CAPTURE_TRANSACTION`).
- **Authorize**: Hold funds (`AUTH_ONLY_TRANSACTION`).
- **Capture**: Capture an authorization (`PRIOR_AUTH_CAPTURE_TRANSACTION`).
- **Cancel**: Void an authorization before capture (`VOID_TRANSACTION`).
- **Refund**: Refund captured transactions (`REFUND_TRANSACTION`), supports full and partial (validated cumulatively).

## DB Schema (Entity Relationships)
- `orders` (1) -> (many) `payment_transactions`
- `orders` (1) -> (many) `refund_transactions`

Each transaction record stores:
- `transactionId` (Authorize.Net transaction id)
- `orderId`
- `transactionType`
- `amount`
- `status`
- `gatewayResponse`
- `timestamp`

## API Endpoints
See `API-SPECIFICATION.yml` for the full REST contract.

Implemented endpoints:
- `POST /api/auth/login`
- `POST /api/payments/purchase`
- `POST /api/payments/authorize`
- `POST /api/payments/capture`
- `POST /api/payments/cancel`
- `POST /api/payments/refund`

