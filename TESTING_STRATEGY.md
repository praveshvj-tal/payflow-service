# TESTING_STRATEGY

## Goals
- Validate business logic for payment flows (state transitions).
- Validate refund logic (partial + full, cumulative limits).
- Validate JWT authentication behavior.
- Validate gateway adapter mapping to Authorize.Net SDK types via unit tests (mocking Authorize.Net client interface in services).

## Test Types
1. **Unit tests (JUnit 5 + Mockito)**
   - `PaymentService`:
     - Purchase success/failure
     - Authorize then capture
     - Cancel allowed only before capture
     - Refund allowed only after capture; refund amount <= remaining
   - `JwtService`:
     - Token generation and validation
   - Controller slice tests:
     - Login returns 401 on bad creds

2. **Repository tests (optional)**
   - Use H2 in-memory DB with JPA create-drop.

## Coverage
- Use JaCoCo via Maven to generate HTML and XML reports under `target/site/jacoco/`.
- Target: **>= 60%** line coverage (per README requirement).

## Non-goals
- No mock gateway implementation is provided for production runtime.
- Integration tests that call the real sandbox are intentionally not required for unit coverage.

