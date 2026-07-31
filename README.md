# Smart Expense Tracker API

A REST API for managing personal expenses, built with **Java 17** and **Spring Boot 3.3**.
Expenses are stored **in memory** — no database, no setup. Interactive docs are served by
**Swagger UI**, and the project ships with a **Dockerfile** for deployment.

## Features

| | |
|---|---|
| Add an expense | `POST /api/expenses` — validated, server-generated id |
| View all expenses | `GET /api/expenses` — ordered by id |
| Filter by category | `GET /api/expenses?category=Food` — case-insensitive |
| Total expenses | `GET /api/expenses/summary` — overall **and** per category |
| Delete an expense | `DELETE /api/expenses/{id}` |
| Get one expense | `GET /api/expenses/{id}` |

Plus: consistent JSON errors for every failure, Swagger/OpenAPI docs, a `/actuator/health`
endpoint, and 41 automated tests.

## Requirements

**JDK 17 or newer.** That is all — the project includes the Maven Wrapper, so you do not need
Maven installed. Check your JDK with:

```bash
java -version
```

> On Windows, use `mvnw.cmd` wherever the commands below say `./mvnw`.

## Install dependencies

```bash
./mvnw -B clean install -DskipTests
```

## Run the server

```bash
./mvnw spring-boot:run
```

The API starts on **http://localhost:8080**. Set `PORT` to use a different port
(`PORT=9090 ./mvnw spring-boot:run`).

Alternatively, run the packaged jar:

```bash
./mvnw -B clean package -DskipTests
java -jar target/expense-tracker-api.jar
```

## Run the tests

```bash
./mvnw -B test
```

41 tests: unit tests for the business logic, HTTP-layer tests for the controller and error
handling, and an end-to-end test that drives the real server over HTTP.

## API documentation (Swagger)

With the server running:

| | |
|---|---|
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI spec (JSON) | http://localhost:8080/v3/api-docs |
| Health check | http://localhost:8080/actuator/health |

## Run with Docker

The image builds the jar itself, so Docker is the only prerequisite.

```bash
docker build -t expense-tracker-api .
docker run --rm -p 8080:8080 expense-tracker-api
```

Or with Compose:

```bash
docker compose up --build
```

Then open http://localhost:8080/swagger-ui.html. To stop: `docker compose down`.

The image runs as a non-root user on a JRE-only base, reads `PORT` and `JAVA_OPTS` from the
environment, and declares a `HEALTHCHECK` against `/actuator/health`.

## Endpoints

| Method | Path | Success | Errors |
|--------|------|---------|--------|
| POST   | `/api/expenses` | `201` created expense | `400` validation / malformed body |
| GET    | `/api/expenses` | `200` array (empty if none) | — |
| GET    | `/api/expenses?category=Food` | `200` filtered array | — |
| GET    | `/api/expenses/summary` | `200` totals | — |
| GET    | `/api/expenses/{id}` | `200` expense | `400` non-numeric id, `404` unknown id |
| DELETE | `/api/expenses/{id}` | `204` no content | `400` non-numeric id, `404` unknown id |

### Example requests

```bash
# Add an expense
curl -X POST http://localhost:8080/api/expenses \
  -H "Content-Type: application/json" \
  -d '{"title":"Coffee","amount":3.50,"category":"Food","date":"2025-01-10"}'

# List all expenses
curl http://localhost:8080/api/expenses

# Filter by category (case-insensitive)
curl "http://localhost:8080/api/expenses?category=food"

# Totals: overall and per category
curl http://localhost:8080/api/expenses/summary

# Delete an expense
curl -X DELETE http://localhost:8080/api/expenses/1
```

### Responses

`POST /api/expenses` → `201`

```json
{ "id": 1, "title": "Coffee", "amount": 3.50, "category": "Food", "date": "2025-01-10" }
```

`GET /api/expenses/summary` → `200`

```json
{
  "total": 13.50,
  "count": 3,
  "byCategory": { "Food": 11.50, "Transport": 2.00 }
}
```

Any failure returns the same shape, e.g. `400`

```json
{
  "timestamp": "2025-01-10T12:30:00.123+05:30",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/expenses",
  "errors": { "title": "title is required", "amount": "amount must be greater than 0" }
}
```

### Validation rules

| Field | Rule |
|-------|------|
| `title` | required, non-blank, at most 120 characters |
| `amount` | required, greater than 0, at most 2 decimal places |
| `category` | required, non-blank, at most 60 characters |
| `date` | required, ISO format `yyyy-MM-dd` |

## Design notes

- **`BigDecimal` for money.** `double` cannot represent 0.10 exactly, so summing amounts as
  doubles drifts (ten additions of 0.10 give 0.9999999999999999). A test asserts the total is
  exactly `1.00`.
- **Case-insensitive categories, consistently.** Filtering ignores case, so the summary groups
  the same way — otherwise `Food` and `food` would filter as one category but show up as two
  lines in the summary. The first-seen spelling is kept as the label.
- **Records and an interface-backed service.** The model and DTOs are immutable `record`s;
  `ExpenseService` is an interface so the controller does not depend on the storage strategy,
  and the HTTP tests can mock it.
- **Deterministic ordering.** The store is a sorted map, so lists always come back in id order
  and summary keys are alphabetical — no flakiness from hash iteration order.
- **Centralised error handling.** One `@RestControllerAdvice` maps not-found, validation,
  malformed JSON, bad path types, wrong HTTP method and unknown routes onto a single JSON
  shape. Unexpected exceptions are logged server-side and return a generic message, never a
  stack trace.

## Project structure

```
expense-tracker-api/
├── README.md
├── AI_NOTES.md
├── pom.xml
├── mvnw / mvnw.cmd / .mvn/          # Maven Wrapper - no local Maven needed
├── Dockerfile
├── docker-compose.yml
├── .dockerignore
├── src/
│   └── main/
│       ├── java/com/example/expensetracker/
│       │   ├── ExpenseTrackerApplication.java
│       │   ├── config/OpenApiConfig.java
│       │   ├── controller/ExpenseController.java
│       │   ├── dto/           ExpenseRequest, SummaryResponse, ErrorResponse
│       │   ├── exception/     ExpenseNotFoundException, GlobalExceptionHandler
│       │   ├── model/Expense.java
│       │   ├── repository/ExpenseRepository.java
│       │   └── service/       ExpenseService (interface) + impl/ExpenseServiceImpl
│       └── resources/application.properties
└── tests/
    └── com/example/expensetracker/
        ├── ExpenseServiceImplTest.java     # business logic, no Spring context
        ├── ExpenseControllerTest.java      # HTTP contract, service mocked
        ├── ExpenseApiIntegrationTest.java  # end to end over real HTTP
        └── ApiDocsAndHealthTest.java       # Swagger + health endpoints
```

> **Layout note:** the assignment asks for `src/` and `tests/` at the repository root. Maven
> normally expects tests under `src/test/java`, so `pom.xml` redirects
> `<testSourceDirectory>` to `tests/`.

## Bonus features

The brief said to pick at most one bonus; this submission includes two: **OpenAPI/Swagger
docs** and **Docker support**.
