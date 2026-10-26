package com.example.homework.notification.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.homework.notification.dto.LegacyNotificationResponse;
import com.example.homework.notification.handler.NotificationHandler;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.repository.LegacyDatabaseManager;

@Service
public class LegacyNotificationEngine {

  private final Map<NotificationChannel, NotificationHandler> handlers = new EnumMap<>(NotificationChannel.class);

  private final LegacyDatabaseManager dbManager;

  public LegacyNotificationEngine(JdbcTemplate jdbcTemplate, List<NotificationHandler> handlers) {
    this.dbManager = new LegacyDatabaseManager(jdbcTemplate);
    for (NotificationHandler handler : handlers) {
      if (this.handlers.put(handler.channel(), handler) != null) {
        throw new IllegalStateException("Multiple handlers for channel " + handler.channel());
      }
    }
    // fail on startup rather than on the first request for a channel nobody handles
    if (this.handlers.size() != NotificationChannel.values().length) {
      throw new IllegalStateException("Missing handler for some of " + List.of(NotificationChannel.values()));
    }
  }

  public synchronized LegacyNotificationResponse processNotification(NotificationChannel channel, String target, String payload)
      throws Exception {

    String safeTarget = target != null ? target.trim() : null;
    String safePayload = payload != null ? payload : "";

    if (channel == null) {
      throw new IllegalArgumentException("Channel is mandatory.");
    }

    if (safeTarget == null || safeTarget.length() == 0) {
      throw new IllegalArgumentException("Target is mandatory.");
    }

    if (dbManager.isUserBlacklistedOrRateLimited(safeTarget)) {
      throw new RuntimeException("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    }

    long id = dbManager.openDispatch(channel, safeTarget, safePayload);

    if (dbManager.getFailureCountFromDatabase() >= 3) {
      dbManager.markAsSkipped(id, "Circuit breaker OPEN via database state.");
      throw new RuntimeException("Circuit breaker OPEN via database state.");
    }

    NotificationHandler handler = handlers.get(channel);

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