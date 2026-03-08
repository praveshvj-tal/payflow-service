# SYSTEM_EXPLANATION

## 1. Project Overview

**PayFlow** is a backend payment processing service.

It exposes REST APIs that let a client:
- **Purchase** (authorize + capture in one step)
- **Authorize** funds (create a hold)
- **Capture** a previously authorized payment
- **Cancel** (void) an authorization before capture
- **Refund** a captured transaction (full or partial)

### Why payment gateways are used
A payment gateway (like Authorize.Net) is the system that:
- connects to card networks/banks,
- performs authorization and settlement,
- returns a **transaction ID** you can use later (capture, void, refund),
- gives you an audit trail of what happened.

This service does **not** “pretend” to process cards. It sends real requests to the **Authorize.Net Sandbox** using the official SDK.

---

## 2. Payment Gateway Integration

### What Authorize.Net is
**Authorize.Net** is a payment gateway provider. In sandbox mode it behaves like the real gateway, but uses test credentials and test cards.

### How PayFlow communicates with Authorize.Net
PayFlow communicates with Authorize.Net via the Java SDK:
- Implementation: `com.payflow.payment_gateway.AuthorizeNetGatewayClientImpl`
- Interface: `com.payflow.payment_gateway.AuthorizeNetGatewayClient`

At a high level the service:
1. Builds a gateway request (amount, card details, and/or a reference transaction ID).
2. Sends it to Authorize.Net using `CreateTransactionController`.
3. Receives a response with:
   - `success` (true/false)
   - `transactionId` (gateway transaction identifier)
   - `message` (human-readable)
   - `rawResponse` (string form of the gateway response)

### Credentials and environment
Gateway credentials are read from configuration (`payflow.authorizeNet.*`), which is typically backed by environment variables:
- `AUTHORIZE_NET_API_LOGIN_ID`
- `AUTHORIZE_NET_TRANSACTION_KEY`
- `AUTHORIZE_NET_ENVIRONMENT` (`sandbox` by default)

If credentials are missing, the gateway client throws an API error (`GATEWAY_CONFIG_MISSING`).

---

## 3. Payment Flows (explained simply)

All payment flows are implemented in `com.payflow.service.PaymentService` and exposed by `com.payflow.controller.PaymentController`.

### 3.1 Purchase (authorize + capture)
**What it means:**
- You charge the card immediately in one call.

**Real-life example:**
- Buying a movie ticket online. You want to charge the customer right away.

**What the system does:**
- Creates an `OrderEntity` with status `CREATED`
- Sends an **AUTH_CAPTURE** transaction to Authorize.Net
- If successful: sets order status to `CAPTURED`
- If declined: sets order status to `FAILED` and returns a gateway error

**API:** `POST /api/payments/purchase`

### 3.2 Authorize (hold funds)
**What it means:**
- The gateway checks the card and **reserves** the amount, but does not transfer money yet.

**Real-life example:**
- Hotel check-in deposit, where the hotel wants a hold first.

**What the system does:**
- Creates an order (`CREATED`)
- Sends an **AUTH_ONLY** transaction to Authorize.Net
- If successful: sets order status to `AUTHORIZED`
- If declined: sets order status to `FAILED`

**API:** `POST /api/payments/authorize`

### 3.3 Capture (settle a previous authorization)
**What it means:**
- You finalize the payment and “take the money” from a previously authorized transaction.

**Real-life example:**
- An e-commerce store authorizes when the order is placed, then captures when it ships.

**Important rule in this system:**
- Capture is only allowed when the order is in `AUTHORIZED` status.

**What the system does:**
- Finds the order by `orderId`
- Verifies order status is `AUTHORIZED`
- Finds the most recent `AUTHORIZE` transaction for that order
- Sends a **PRIOR_AUTH_CAPTURE** transaction referencing that authorization transaction ID
- If successful: sets order status to `CAPTURED`

**API:** `POST /api/payments/capture`

### 3.4 Cancel (void an authorization)
**What it means:**
- You cancel a hold before money is captured/settled.

**Real-life example:**
- Customer cancels an order before it ships, when you only placed an authorization.

**Important rule in this system:**
- Cancel is only allowed when the order is `AUTHORIZED`.

**What the system does:**
- Looks up the latest `AUTHORIZE` transaction
- Sends a **VOID** transaction to Authorize.Net referencing that authorization
- If successful: sets order status to `CANCELLED`

**API:** `POST /api/payments/cancel`

### 3.5 Refund (full or partial)
**What it means:**
- You return money to the customer after capture.

**Real-life example:**
- Customer returns a product and you refund $10.00.
- Or partial refund: you refund $2.00 because shipping was late.

**Important rules in this system:**
- Refund is only allowed when the order is `CAPTURED`.
- Total successful refunded amount cannot exceed the original order amount.

**What the system does (simplified):**
- Reads prior successful refunds for the order and calculates `alreadyRefunded`
- Rejects refund if `alreadyRefunded + requestedRefund > orderAmount`
- Finds a transaction ID to refund:
  - prefers latest `CAPTURE` transaction
  - if none exists, tries latest `PURCHASE` transaction
  - if neither exists: refund is rejected
- Sends a **REFUND** transaction to Authorize.Net
- Stores a `RefundTransactionEntity` with status `SUCCESS`/`FAILED`
- If refund makes total refunded equal to order amount: sets order status to `REFUNDED`

**API:** `POST /api/payments/refund`

---

## 4. Example Payment Scenario

Here’s a real-world story using the system’s flows.

### Scenario: Customer buys a product and later gets a refund

1) **Customer places an order**
- The client calls **Authorize** to hold funds.
- Order becomes `AUTHORIZED`.

2) **Store ships the product**
- The client calls **Capture** with the same `orderId`.
- Order becomes `CAPTURED`.

3) **Customer returns the product**
- The client calls **Refund** (full amount).
- Refund transaction is stored.
- Order becomes `REFUNDED` if the refund is full.

---

## 5. System Components

The project follows a layered structure.

### Controller (HTTP layer)
- `AuthController`
  - `POST /api/auth/login` returns a JWT
- `PaymentController`
  - Exposes `/api/payments/*` endpoints

Controllers:
- accept JSON requests,
- validate them (Bean Validation annotations),
- call the service layer,
- return JSON responses.

### Service (business logic)
- `PaymentService`
  - decides whether a flow is valid (ex: capture requires `AUTHORIZED`)
  - calls the gateway
  - updates order and transaction records

### Repository (database layer)
Spring Data JPA repositories:
- `OrderRepository`
- `PaymentTransactionRepository`
- `RefundTransactionRepository`

They persist orders and transaction history.

### Payment Gateway adaptor
- `AuthorizeNetGatewayClient` (interface)
- `AuthorizeNetGatewayClientImpl` (Authorize.Net Java SDK implementation)

This isolates gateway-specific code from business logic.

### Security (JWT)
- `JwtService` creates and validates JWT tokens.
- `JwtAuthenticationFilter` reads the `Authorization: Bearer <token>` header and sets the authenticated user.
- `SecurityConfig` configures Spring Security.

Public routes (no JWT required) include:
- `/api/auth/login`
- `/v3/api-docs/**`
- `/swagger-ui/**`, `/swagger-ui.html`
- `/actuator/health`

All other routes require a valid JWT.

---

## 6. Database Explanation

### Main tables/entities

#### `orders` (`OrderEntity`)
Stores the “business order” being paid.
- `id` (UUID)
- `amount`
- `currency`
- `status` (examples used in code: `CREATED`, `AUTHORIZED`, `CAPTURED`, `CANCELLED`, `FAILED`, `REFUNDED`)
- `createdAt`

#### `payment_transactions` (`PaymentTransactionEntity`)
Stores gateway results for payment actions.
- linked to an order via `order_id`
- `transactionId` (Authorize.Net transaction ID)
- `transactionType` (`PURCHASE`, `AUTHORIZE`, `CAPTURE`, `CANCEL`)
- `amount`
- `status` (`SUCCESS` or `FAILED`)
- `gatewayResponse` (raw gateway string)
- `timestamp`

#### `refund_transactions` (`RefundTransactionEntity`)
Stores gateway results for refunds.
- linked to an order via `order_id`
- `transactionId` (refund transaction ID)
- `transactionType` (`REFUND`)
- `amount`
- `status` (`SUCCESS` or `FAILED`)
- `gatewayResponse`
- `timestamp`

### Relationship overview

```
Order (orders)
  1 ---- * PaymentTransaction (payment_transactions)
  1 ---- * RefundTransaction  (refund_transactions)
```

This means one order can have multiple payment transactions over time (authorize then capture, or purchase, etc.), and multiple refunds (partial refunds).

---

## 7. Error Handling (structured responses)

The service throws `ApiException` for known errors (invalid flow, not found, gateway declined, etc.).

`GlobalExceptionHandler` converts errors into a simple JSON format:

```json
{ "errorCode": "SOME_CODE", "message": "Human readable message" }
```

Examples of error codes used in code:
- `ORDER_NOT_FOUND`
- `INVALID_FLOW`
- `INVALID_REFUND_AMOUNT`
- `GATEWAY_DECLINED`
- `GATEWAY_CONFIG_MISSING`
- `AUTH_INVALID_CREDENTIALS`
- `AUTH_INVALID_TOKEN`
- `VALIDATION_ERROR`

---

## 8. How to Test APIs Using Swagger

Swagger UI is available at:
- `http://localhost:8080/swagger-ui.html`

### Step 1: Login (get a JWT)
1. Open Swagger UI.
2. Call: `POST /api/auth/login`
3. Send JSON:

```json
{ "username": "admin", "password": "admin" }
```

4. Copy `accessToken` from the response.

### Step 2: Set the token in Swagger
1. Click **Authorize** in Swagger.
2. Paste:

```
Bearer <accessToken>
```

3. Click **Authorize**.

### Step 3: Call Purchase
- `POST /api/payments/purchase`
- Example request:

```json
{
  "amount": 10.00,
  "currency": "USD",
  "card": {
    "cardNumber": "4111111111111111",
    "expirationDate": "2030-12",
    "cardCode": "123"
  }
}
```

**Expected result (success):**
- HTTP 200
- `orderStatus` becomes `CAPTURED`
- response includes a `transactionId`

### Step 4: Call Authorize
- `POST /api/payments/authorize`

**Expected result (success):**
- `orderStatus` becomes `AUTHORIZED`

### Step 5: Call Capture
- `POST /api/payments/capture`

Use the `orderId` from the authorize response:

```json
{ "orderId": "<orderId>", "amount": 10.00 }
```

**Expected result (success):**
- `orderStatus` becomes `CAPTURED`

### Step 6: Call Refund
- `POST /api/payments/refund`

Use the `orderId` from a captured order:

```json
{
  "orderId": "<orderId>",
  "amount": 5.00,
  "card": {
    "cardNumber": "4111111111111111",
    "expirationDate": "2030-12",
    "cardCode": "123"
  }
}
```

**Expected result:**
- HTTP 200
- `transactionType` is `REFUND`
- If refunded amount equals the full order amount, `orderStatus` may become `REFUNDED`.

---

## 9. Example Full Workflow (Purchase → Refund)

This is a full journey that uses the simplest path.

1. **Login** → get JWT.
2. **Purchase** `POST /api/payments/purchase`
   - Order created → captured in one step.
3. **Refund** `POST /api/payments/refund`
   - Refund is executed against the latest capture/purchase transaction.
   - Refund record is stored.
   - Order may become `REFUNDED` if the refund is full.

### Alternative full workflow (Authorize → Capture → Refund)

1. Login
2. Authorize (order becomes `AUTHORIZED`)
3. Capture (order becomes `CAPTURED`)
4. Refund (partial or full)

---

## Appendix: API endpoints (from `API-SPECIFICATION.yml`)

- `POST /api/auth/login`
- `POST /api/payments/purchase`
- `POST /api/payments/authorize`
- `POST /api/payments/capture`
- `POST /api/payments/cancel`
- `POST /api/payments/refund`

