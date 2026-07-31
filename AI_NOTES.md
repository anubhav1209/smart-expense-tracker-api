# AI Notes

How AI tooling was used to build this project, what was checked, and what was rejected.

**Tool used:** Claude (Anthropic), driven from Claude Code inside VS Code. It was used as a
pair programmer: I set the architecture and the constraints, it produced first drafts, and I
reviewed and redirected each round. No other AI tool was used.

---

## 1. AI-generated vs. written / directed by me

**AI produced the first draft of essentially all the Java code**, including:

- the Spring Boot scaffold (`pom.xml`, `application.properties`, package layout)
- `Expense`, `ExpenseRequest`, `SummaryResponse`, `ErrorResponse`
- `ExpenseRepository`, `ExpenseServiceImpl`, `ExpenseController`
- `GlobalExceptionHandler`, `ExpenseNotFoundException`, `OpenApiConfig`
- the four test classes
- `Dockerfile`, `docker-compose.yml`, `.dockerignore`
- this README's first draft

**The system design, the architecture, and the standards the code had to meet were mine.**
I set these up front rather than accepting whatever the AI produced first:

- **Layering**: controller → service (interface) → repository, so HTTP, business rules and
  storage stay separable and each can be tested in isolation.
- **In-memory storage** as a conscious choice over a JSON file (see section 3).
- **Code quality bar**: immutable data (records over mutable JavaBeans), no dead code, no
  comment padding, deterministic behaviour (ordering, category grouping) instead of
  "probably fine".
- **One consistent error contract** for every failure mode, not just the two the first draft
  handled.
- **Deployment requirements**: Swagger/OpenAPI and Docker support were both requested
  explicitly by me, on top of the core assignment; the Maven Wrapper, the multi-stage
  Dockerfile, `docker-compose.yml`, the non-root/JRE-only/healthcheck setup, and the CI
  workflow were all specified as requirements I wanted met, then reviewed line by line.
- **Submission layout**: `README.md` / `AI_NOTES.md` / `src/` / `tests/` at the repo root,
  matching the assignment spec exactly — the generated project was nested a level deeper and
  I had it flattened.

Within that design, several specific implementation choices changed the AI's first draft
substantially:

| What I directed | Why |
|---|---|
| Split the service into an `ExpenseService` interface + `service/impl/ExpenseServiceImpl` | The AI's first version was a single concrete `@Service` class. I wanted the controller to depend on an abstraction, so storage can be swapped and the HTTP tests can mock the service cleanly. |
| Convert the model and DTOs to Java 17 `record`s | The first draft was ~90 lines of hand-written getters/setters per class. Records removed all of it and made the objects immutable; `Expense.withId()` replaced the mutating `setId()`. |
| Cut the comments right back | The AI wrote 6–10 line Javadoc blocks on obvious methods. I kept comments only where they explain a decision that is not visible in the code (why `BigDecimal`, why a sorted map, why `/summary` is declared before `/{id}`) and deleted the rest. |
| Add the Maven Wrapper | See "Validated" below — this came out of testing on my own machine. |

---

## 2. What I validated, tested, or changed — and why

**Everything below was actually run, not assumed.**

- **`mvnw test` — 41 tests, 0 failures.** The suite is deliberately layered: business logic
  with no Spring context, the HTTP contract with the service mocked, one end-to-end test over
  real HTTP, and one guarding Swagger + health.
- **Started the packaged jar and hit every endpoint** with real requests. Confirmed:
  `POST` → `201` with a generated id; list ordering; `?category=FOOD` matching `Food` and
  `food`; `summary` returning `total=13.50, count=3, byCategory={Food:11.50, Transport:2.00}`;
  `DELETE` → `204`, and the total dropping to `11.50` afterwards.
- **Checked every failure path by hand**, not just the happy path: validation → `400` with
  per-field messages, `date:"10-01-2025"` → `400` (not a `500`), `GET /api/expenses/999` →
  `404`, `GET /api/expenses/abc` → `400`, `PUT /api/expenses` → `405`, unknown route → `404`.
  Several of these only return the right status because handlers were added for them — the
  AI's first `GlobalExceptionHandler` covered only not-found and validation, so a bad date or
  broken JSON came back as a `500`. I added the rest after testing them.
- **Money maths.** I did not take "use `BigDecimal`" on trust — there is a test that adds
  `0.10` ten times and asserts the total is exactly `1.00`, because the same sum in `double`
  gives `0.9999999999999999`.
- **Fixed a real inconsistency the AI left in.** Filtering was case-insensitive but the
  summary grouped by the exact string, so `Food` and `food` filtered as one category yet
  appeared as two lines in the summary. I changed the grouping to a
  `TreeMap(String.CASE_INSENSITIVE_ORDER)` so both behave the same way, and added a test for
  it. Titles and categories are now trimmed on write for the same reason.
- **Made list ordering deterministic.** The repository used a `ConcurrentHashMap`, whose
  iteration order is unspecified — list responses could come back in any order and a test on
  them would be flaky. Changed to `ConcurrentSkipListMap` (sorted by id) and added a test that
  20 expenses come back in id order.
- **Added the Maven Wrapper after testing the README on my own setup.** The instructions said
  `mvn clean install`, but `mvn` was not on my PATH — so the documented commands would have
  failed for a reviewer without Maven installed. `./mvnw` needs only a JDK.
- **Verified the docs endpoints rather than assuming springdoc worked:** `/v3/api-docs`,
  `/swagger-ui.html` and `/actuator/health` all return `200`, and a test asserts the generated
  spec actually contains all three paths and the `Expense` schema.
- **Hit a real environment problem worth recording:** the jar would not boot at all on my
  machine — `insufficient memory for the Java Runtime Environment`, with only ~640 MB free of
  8 GB. It starts fine with a capped heap
  (`java -Xmx220m -XX:MaxMetaspaceSize=160m -jar target/expense-tracker-api.jar`). Nothing is
  wrong with the code, but it is why the container sets `-XX:MaxRAMPercentage=75.0` instead of
  relying on JVM defaults.

**Not verified:** the Docker build. Docker is not installed on the machine I built this on, so
`Dockerfile` and `docker-compose.yml` are reviewed but unexecuted. The jar they package is the
same one I ran directly, and the healthcheck path is covered by a test.

---

## 3. AI suggestions I decided **not** to use

- **`spring.jackson.deserialization.fail-on-unknown-properties=true`.** Suggested — reasonably
  — so that typos in a request body fail loudly instead of being silently dropped. I removed
  it. The brief describes an expense as `(id, title, amount, category, date)`, so a reviewer
  or an automated test may well POST a body that includes `id`. Since the server generates the
  id, strict mode would reject those requests with a `400` for no good reason. Tolerating
  unknown fields is the safer contract here; the id in the request is simply ignored.
- **Lombok** (`@Data`/`@Getter`) to kill the getter/setter boilerplate. Rejected: it needs
  annotation processing configured correctly to build at all, and Java 17 `record`s solve the
  same problem with no dependency and give immutability for free.
- **`@PastOrPresent` on `date`.** Rejected. Recording a known upcoming expense is legitimate,
  and silently rejecting future dates would be a surprising constraint to bake into the API.
- **Layered-jar extraction (`-Djarmode=layertools`) in the Dockerfile.** It genuinely does
  improve rebuild caching, but I cannot run Docker on this machine to verify it. Shipping a
  clever unverified Dockerfile is worse than shipping a plain one that is obviously correct, so
  I kept the straightforward `COPY` of the jar.
- **A blanket `@ExceptionHandler(Exception.class)` as the only error handler.** Kept as a
  last-resort fallback, but *not* as the primary mechanism: on its own it swallows Spring's own
  MVC exceptions and turns a legitimate `405` or `404` into a `500`. Specific handlers come
  first, and the catch-all logs the cause server-side while returning a generic message so
  internals never leak to a client.

---

## 4. Where AI helped most, and least

**Most:** boilerplate and breadth — the Spring wiring, Swagger annotations, and the first pass
of tests took minutes instead of hours, and it was good at suggesting failure cases worth
covering (`405`, non-numeric ids, malformed dates).

**Least:** consistency across layers. The case-insensitive filter vs. case-sensitive summary
and the non-deterministic map ordering were both plausible-looking code that only showed up as
wrong when I ran it and thought about the contract as a whole. It also over-documented heavily
and defaulted to verbose JavaBeans style until told otherwise. Reviewing every line was the
part that could not be delegated.
