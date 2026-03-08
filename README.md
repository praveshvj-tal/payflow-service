# payflow-service
PayFlow is a backend payment processing service that integrates with the Authorize.Net Sandbox API to handle secure payment transactions. The system supports purchase, authorize/capture flows, cancellations, and refunds while maintaining transaction history and enforcing secure JWT-based authentication for service endpoints.

## Tech Stack
- Java 21, Spring Boot
- Spring Security (JWT)
- Spring Data JPA
- PostgreSQL (Docker) + H2 (tests)
- Maven
- JUnit 5 + Mockito + JaCoCo
- OpenAPI/Swagger (`/swagger-ui.html`)

## Configuration
All sensitive values are configured via environment variables.

### PayFlow login (JWT issuer)
- `PAYFLOW_USERNAME` (default: `admin`)
- `PAYFLOW_PASSWORD` (default: `admin`)

### JWT
- `JWT_SECRET` (required in real environments)

### Database
- `DB_HOST` (default: `localhost`)
- `DB_PORT` (default: `5432`)
- `DB_NAME` (default: `payflow`)
- `DB_USERNAME` (default: `payflow`)
- `DB_PASSWORD` (default: `payflow`)

### Authorize.Net Sandbox
- `AUTHORIZE_NET_API_LOGIN_ID` (required)
- `AUTHORIZE_NET_TRANSACTION_KEY` (required)
- `AUTHORIZE_NET_ENVIRONMENT` (default: `sandbox`)

## Running locally

```bash
mvn clean test
mvn spring-boot:run
```

The app starts on `http://localhost:8080`.

## Running with Docker Compose

```bash
docker compose up --build
```

## API usage (high level)
1. Login to get a JWT:
   - `POST /api/auth/login`
2. Call payment endpoints with `Authorization: Bearer <token>`:
   - `POST /api/payments/purchase`
   - `POST /api/payments/authorize`
   - `POST /api/payments/capture`
   - `POST /api/payments/cancel`
   - `POST /api/payments/refund`

Full request/response schemas are defined in `API-SPECIFICATION.yml`.

## Tests and coverage

```bash
mvn test
```

Coverage report:
- `target/site/jacoco/index.html`

---

IMPORTANT:
All requirements in this repository must be implemented exactly as written.
Do not add assumptions or features not mentioned in this document.

Payment processing System

Build a robust backend application that handles payment integration with Authorize.Net Sandbox API. The vision is for all the Developers to work on Payment gateway integration which is a very common task in many domains and utilize AI tools to the fullest to overcome the challenges which come with this task. The service must support core payment flows like purchase, refund, cancel, authorize/capture.
You will build a service, which will support these features using Authorize.net as payment gateway.

1. Core Functional Requirements
   Implement the following flows against Authorize.Net sandbox: 
Purchase (auth + capture in one step). 
Authorize + Capture (two-step). 
Cancel (before capture). 
Refunds (full + partial). 
Expectations: 
Expose endpoints for each action: Purchase, Authorize, Capture, Cancel, Refund
   Use JWT authentication for your own service endpoints. 
API key–based integration with Authorize.Net (sandbox credentials). 
Persist orders & transaction history in DB. 
Return clear error responses for invalid requests. 
Provide unit tests with coverage report. 

2. Technical Constraints & Rules
                                                                                                                                                                                                                                                                    Must integrate directly with Authorize.Net Sandbox API.
                                                                                                                                                                                                                                                                    Language/stack of your choice (Java, Python, JS/TS, C#, Go, etc.).
                                                                                                                                                                                                                                                                    No third-party “all-in-one” wrappers—use official SDK if available for your language.
                                                                                                                                                                                                                                                                    Must support unit testing (≥60% coverage).



3. Deliverables
   Create a private GitHub repo and share with the below members:
   dmistryTal
   nileshmallick1606
   Sachin-Salunke-Talentica

Kindly note the names of each of the expected files should be the same. The automated evaluation mechanism expects that those file names are accurate, if not then it will impact the final score.
Your submission will be a single private GitHub repository containing the following:
Source Code: The complete, running source code for the application.

README.md: A clear overview of the project and detailed instructions on how to set up the database and run the application and its background workers.

PROJECT_STRUCTURE.md: Explaining the structure of the project and the purpose for each of the folder and key modules.

Architecture.md: A simple document or Postman collection defining the APIendpoints you built.
Overview of flows implemented. 
DB schema & entity relationships. 

API-SPECIFICATION.yml: A simple document or Postman collection defining the API endpoints you built.
The file name should be POSTMAN_COLLECTION.json in case of a postman collection.
The file name should be API-SPECIFICATION.md if it is a markdown file.
The file name should be API-SPECIFICATION.yml if it is an API sepecification file.

docker-compose.yml: A single, working Docker Compose file that starts all required components of your system for easy validation.

CHAT_HISTORY.md: A summary document that chronicles your design journey with your AI assistant, highlighting key decision points and how you used AI to evaluate alternatives.

TESTING_STRATEGY.md – Plan and Strategy for preparing Test cases.  
 
TEST_REPORT.md – unit test coverage summary. 
 
Screenshots:
Screenshot of their database view showing stored transactions (all types).
Screenshot of the Authorize.Net sandbox portal showing the same transactions.

Video: An 5-7 min video explaining:
Walkthrough of code, design.
Explain the journey from initial brainstorming till the final implementation and the conversation with the coding assistant.
Key decisions and trade-offs.
Demo of the entire working of the application.
Test case coverage %
Upload the video on your one drive and share the access with the below members:
Dipen.mistry@talentica.com
Nilesh.Mallick@talentica.com
Sachin.Salunke@talentica.com
