# Notification Dispatch Service

Sends `EMAIL`, `SMS` and `PUSH` notifications, stores the outcome of each attempt, and rejects blocked or rate-limited recipients. Repeated failures trigger a circuit breaker.

This repository is a refactoring of a legacy Spring 4 application. The original assignment is in [ASSIGNMENT.md](ASSIGNMENT.md).

## Running tests

```bash
./gradlew test
```

> Until the Gradle upgrade lands, Gradle must run on JDK 8 (set `JAVA_HOME` accordingly).

## Decisions

Notable design decisions and trade-offs are recorded here; the commit history covers the step-by-step changes.
