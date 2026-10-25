# Notification Dispatch Service

Sends `EMAIL`, `SMS` and `PUSH` notifications, stores the outcome of each attempt, and rejects blocked or rate-limited recipients. Repeated failures trigger a circuit breaker.

This repository is a refactoring of a legacy Spring 4 application. The original assignment is in [ASSIGNMENT.md](ASSIGNMENT.md).

## Running tests

```bash
./gradlew test
```

> Gradle must run on JDK 17+ (set `JAVA_HOME` or the IntelliJ Gradle JVM accordingly).

## Decisions

Notable design decisions and trade-offs are recorded here; the commit history covers the step-by-step changes.
