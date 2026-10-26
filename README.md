# Notification Dispatch Service

Sends `EMAIL`, `SMS` and `PUSH` notifications, stores the outcome of each attempt, and rejects blocked or rate-limited recipients. Repeated delivery failures on a channel open a circuit breaker for that channel.

This repository is a refactoring of a legacy Spring 4 application. The original assignment is in [ASSIGNMENT.md](ASSIGNMENT.md).

## Running

Requires JDK 25 (Gradle itself needs JDK 17+; set `JAVA_HOME` or the IntelliJ Gradle JVM accordingly).

```bash
./gradlew bootRun
```

For local development, run with the `dev` profile, which enables Swagger UI and the H2 console:

```bash
./gradlew bootRun --args='--spring.profiles.active=dev'
```

Run the tests:

```bash
./gradlew test
```

## API

| Method and path | Purpose |
|---|---|
| `POST /api/v1/notifications` | Send a notification: `{"channel": "EMAIL", "target": "...", "payload": "..."}` |
| `GET /api/v1/notifications?page=0&size=20` | Paged history, newest first |
| `GET /api/v1/blocked-recipients` | List blocked recipients |
| `POST /api/v1/blocked-recipients` | Block a recipient: `{"target": "...", "reason": "..."}` |
| `DELETE /api/v1/blocked-recipients/{id}` | Unblock a recipient |

Errors use ProblemDetail: 400 invalid input or unsupported channel, 409 recipient already blocked, 422 blocked recipient, 429 rate limit, 502 delivery failure, 503 circuit breaker open.

## Development tools

Available only with the `dev` profile:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI spec (JSON): http://localhost:8080/v3/api-docs
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:demo`, user `sa`, empty password)

## Decisions

Notable design decisions and trade-offs are recorded here; the commit history covers the step-by-step changes.

- **Gradle 7.6 → 9.8 first, on its own.** Gradle 7.6 cannot build for modern Java, so it had to move before Java. Gradle 9 no longer runs tests on Java 7, so the toolchain moved to Java 8 in the same step, which legacy Spring 4.3 still supports. The wrapper's distribution checksum is pinned so downloads are verified.
- **Java 8 → 25 and Spring 4.3 → Spring Boot 4.1 together.** They cannot be split: Spring 4.3 cannot read Java 17+ class files, and Boot 4 requires Java 17+. Java 25 is the current LTS. The XML contexts, `web.xml` and WAR packaging were replaced by Boot auto-configuration with embedded Tomcat. Business code was left untouched in that commit, and the existing tests (moved to JUnit Jupiter with the same assertions) show the behaviour is unchanged.
- **Swagger UI via springdoc-openapi.** Added as a development aid: endpoints can be tried from the browser, and the docs are generated from the controllers so they can't drift from the code. It is enabled only in the `dev` profile, together with the H2 console: both expose internals (the API surface, and full database access without a password) and are off by default.
- **Packages by responsibility.** Code under `notification` is split into `controller`, `service`, `repository`, `model`, `dto`, `sender`, `exception` and `config`. Even for a small app this gives every class an obvious home and makes layer dependencies visible in imports; the trade-off is that classes must be `public` to cross package boundaries.
- **Errors as ProblemDetail (RFC 9457).** Previously every failure returned 500. Custom exceptions are mapped by `GlobalExceptionHandler` to specific status codes (400 invalid input, 422 blocked recipient, 429 rate limit, 502 delivery failure, 503 circuit breaker open) using the standard format Spring also uses for its own errors. Unexpected errors return a generic 500 and are logged in full.
- **Liquibase schema and Spring Data JDBC.** The `ntf_tx` table and `LegacyDatabaseManager` are replaced by a `notification` table with readable columns, a `Notification` record and `NotificationRepository`. Spring Data JDBC was chosen over JPA: one table with simple writes needs no lazy loading or dirty checking. Ids are database-generated UUID v7 (time-ordered, unlike the unsafe `max(id)+1`); since Liquibase does not translate functions, the generator is a changelog property per database. No baseline changeset for the old table: the database is in-memory with no data to migrate.
- **Dropped `failureCount`, `dispatchCount` and `blocked` from the API.** They were internal state copied onto every row. The circuit breaker is now derived from history: open when the last 3 completed sends on a channel all failed.
- **No `synchronized` and no wrapping transaction on `processNotification`.** The legacy lock serialised every request, including the slow call to the channel provider, and only worked within one JVM. Without it, the rate limit and circuit breaker checks are not atomic with the insert, so under concurrent bursts a few extra requests can slip through; that is acceptable for these safeguards. A single transaction is avoided on purpose: it would hold a database connection during the external call and roll back the `FAILED` rows that record failures. Each `save` commits on its own.
- **Circuit breaker fails fast.** It is checked before the notification is stored, and a rejected request is logged instead of saved as a `REJECTED` row as in the legacy code. Rejections belong in logs and metrics, while delivery failures stay tracked as `FAILED` rows.
- **Circuit breaker closes after a cooldown.** The legacy breaker never closed once open, since every rejected row copied the failure count forward; it needed a restart. Now it stays open for `circuit-breaker-open-duration` (30s) after the last failure, then lets the next request through: a success closes it, a failure opens it for another 30s.
- **One circuit breaker per channel.** The legacy breaker was global, so failing emails also blocked SMS and PUSH. Common practice is one breaker per downstream dependency, and each channel stands for a different provider. Every delivery failure counts, including recipient errors such as a bad address; with real providers only provider-side errors (timeouts, 5xx) should count.
- **Blocked recipients in a table.** Blocked recipients are stored in a `blocked_recipient` table and managed through `/api/v1/blocked-recipients` (list, block, unblock by id). Matching ignores case and surrounding spaces, so addresses are stored lowercase; a unique constraint prevents duplicates, and blocking twice returns 409. Unblocking deletes the row instead of keeping a history, which is enough for enforcement; an audit trail would need a separate log table.
- **Paged history.** The legacy history returned only the newest 20 rows, so anything older could not be reached. `GET /api/v1/notifications` now takes `page` and `size` (default 20, capped at 100) and returns Spring Data's stable `{content, page}` format instead of a bare array. The order is always newest first; a client-supplied `sort` is ignored, so clients cannot sort on arbitrary columns. The `/latest` endpoint was removed: the newest notification is `GET /api/v1/notifications?size=1`, and the endpoint's original purpose, exposing the engine state copied onto the newest row, is no longer relevant.
- **No update endpoint for notifications.** A notification row records a delivery attempt that has already happened, since sending is synchronous. Editing its target, payload or status afterward would rewrite the failure history that the rate limit and circuit breaker are based on. A resend is a new attempt and goes through `POST` again, with the same safeguards.