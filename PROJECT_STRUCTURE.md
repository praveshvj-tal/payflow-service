# PROJECT_STRUCTURE

This project follows a clean layered architecture.

## Root
- `pom.xml` – Maven build definition (Java 21, Spring Boot, tests, JaCoCo coverage).
- `Dockerfile` – Container build for the Spring Boot application.
- `docker-compose.yml` – Starts Postgres + the application.
- `API-SPECIFICATION.yml` – OpenAPI specification for the REST endpoints.

## Source
- `src/main/java/com/payflow`
  - `controller/` – REST controllers (`AuthController`, `PaymentController`).
  - `service/` – Business logic (`PaymentService`) enforcing valid flows.
  - `payment_gateway/` – Authorize.Net gateway adapter (official SDK).
  - `security/` – JWT token generation + request authentication filter + Spring Security config.
  - `repository/` – Spring Data JPA repositories.
  - `entity/` – JPA entities persisted to the DB (`OrderEntity`, `PaymentTransactionEntity`, `RefundTransactionEntity`).
  - `config/` – App configuration properties (`PayflowProperties`).
  - `exception/` – Exceptions and global error handler.

- `src/main/resources/`
  - `application.yml` – Main config (Postgres, JWT, Authorize.Net credentials via env vars).
  - `application-test.yml` – Test config (H2 in-memory).

## Tests
- `src/test/java/com/payflow`
  - `service/PaymentServiceTest` – Unit tests for core flow validation.
  - `security/JwtServiceTest` – JWT generation/validation tests.
  - `controller/AuthControllerTest` – Login endpoint security behavior.

