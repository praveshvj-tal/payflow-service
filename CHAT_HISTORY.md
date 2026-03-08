# CHAT_HISTORY

## Summary of design journey

1. **Requirements review**
   - Identified mandatory flows: Purchase, Authorize, Capture, Cancel, Refund.
   - Noted constraints: Authorize.Net Sandbox integration using official SDK, JWT auth for service endpoints, persistence of orders and transaction history, unit tests with >=60% coverage, required deliverable filenames.

2. **Architecture decisions**
   - Selected Java 21 + Spring Boot with layered architecture (controller/service/gateway/repository/entity/security/config/exception).
   - Implemented a thin gateway adapter (`AuthorizeNetGatewayClient`) to isolate Authorize.Net SDK specifics.

3. **State model**
   - Orders transition through: `CREATED` -> `AUTHORIZED` -> `CAPTURED`.
   - Purchase sets `CAPTURED` in a single step.
   - Cancel is allowed only from `AUTHORIZED`, producing `CANCELLED`.
   - Refund is allowed only from `CAPTURED`; when fully refunded, order becomes `REFUNDED`.

4. **Testing approach**
   - Unit tests for service flow validation with mocked gateway.
   - JWT token tests for generation + verification.
   - Controller slice test for login error response.

5. **Docker**
   - Added Dockerfile + docker-compose with Postgres for easy validation.

