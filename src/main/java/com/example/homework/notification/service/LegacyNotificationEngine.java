package com.example.homework.notification.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.homework.notification.dto.LegacyNotificationResponse;
import com.example.homework.notification.handler.NotificationHandler;
import com.example.homework.notification.repository.LegacyDatabaseManager;

@Service
public class LegacyNotificationEngine {

  private final Map<String, NotificationHandler> handlers;

  private final LegacyDatabaseManager dbManager;

  public LegacyNotificationEngine(JdbcTemplate jdbcTemplate, List<NotificationHandler> handlers) {
    this.dbManager = new LegacyDatabaseManager(jdbcTemplate);
    this.handlers = handlers.stream().collect(Collectors.toMap(NotificationHandler::type, Function.identity()));
  }

  public synchronized LegacyNotificationResponse processNotification(String type, String target, String payload)
      throws Exception {

    String safeType = type != null ? type.trim().toUpperCase() : "";
    String safeTarget = target != null ? target.trim() : null;
    String safePayload = payload != null ? payload : "";

    if (safeTarget == null || safeTarget.length() == 0) {
      throw new IllegalArgumentException("Target is mandatory.");
    }

    if (dbManager.isUserBlacklistedOrRateLimited(safeTarget)) {
      throw new RuntimeException("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    }

    long id = dbManager.openDispatch(safeType, safeTarget, safePayload);

    if (dbManager.getFailureCountFromDatabase() >= 3) {
      dbManager.markAsSkipped(id, "Circuit breaker OPEN via database state.");
      throw new RuntimeException("Circuit breaker OPEN via database state.");
    }

    NotificationHandler handler = handlers.get(safeType);
    if (handler == null) {
      System.out.println("LOGGING TO DB: Unknown type attempted -> " + type);
      dbManager.recordUnsupportedType(id, safeType);
      throw new Exception("Unsupported type: " + type);
    }

    try {
      handler.execute(safeTarget, safePayload);
      dbManager.resetDatabaseFailures(id);
      return LegacyNotificationResponse.from(dbManager.getDispatchById(id));
    } catch (Exception e) {
      dbManager.recordDatabaseFailure(id, safeTarget, e.getMessage());
      throw e;
    }
  }

  public List<LegacyNotificationResponse> getHistory() {
    return dbManager.getHistory().stream().map(LegacyNotificationResponse::from).toList();
  }

  public LegacyNotificationResponse getLatestState() {
    return LegacyNotificationResponse.from(dbManager.getLatestState());
  }
}