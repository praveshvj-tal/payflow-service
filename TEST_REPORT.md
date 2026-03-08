# TEST_REPORT

## How coverage is generated
- Unit tests are executed with Maven Surefire.
- JaCoCo agent is attached during tests and produces a coverage report.

Expected output directory after running tests:
- `target/site/jacoco/index.html`

## Current unit test suite
- `PaymentServiceTest`
- `JwtServiceTest`
- `AuthControllerTest`

## Coverage summary
Run the test command and check the JaCoCo report:
- Total line coverage must be **>= 60%**.

(When running in CI/automation, the evaluator should open `target/site/jacoco/index.html` or parse `target/site/jacoco/jacoco.xml`.)

