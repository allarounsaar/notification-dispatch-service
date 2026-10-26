package com.example.homework.notification.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.InvalidNotificationRequestException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RateLimitExceededException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.handler.NotificationHandler;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.repository.LegacyDatabaseManager;

@Service
public class NotificationService {

  private final Map<NotificationChannel, NotificationHandler> handlers = new EnumMap<>(NotificationChannel.class);

  private final LegacyDatabaseManager dbManager;

  public NotificationService(JdbcTemplate jdbcTemplate, List<NotificationHandler> handlers) {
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

  public synchronized NotificationResponse processNotification(NotificationChannel channel, String target, String payload) {

    String safeTarget = target != null ? target.trim() : null;
    String safePayload = payload != null ? payload : "";

    if (channel == null) {
      throw new InvalidNotificationRequestException("Channel is mandatory.");
    }

    if (safeTarget == null || safeTarget.length() == 0) {
      throw new InvalidNotificationRequestException("Target is mandatory.");
    }

    if (dbManager.isRecipientBlocked(safeTarget)) {
      throw new RecipientBlockedException("Recipient is blocked.");
    }

    if (dbManager.isRateLimited(safeTarget)) {
      throw new RateLimitExceededException("Rate limit exceeded for recipient.");
    }

    long id = dbManager.openDispatch(channel, safeTarget, safePayload);

    if (dbManager.getFailureCountFromDatabase() >= 3) {
      dbManager.markAsSkipped(id, "Circuit breaker OPEN via database state.");
      throw new CircuitBreakerOpenException("Circuit breaker OPEN via database state.");
    }

    NotificationHandler handler = handlers.get(channel);

    try {
      handler.execute(safeTarget, safePayload);
      dbManager.resetDatabaseFailures(id);
      return NotificationResponse.from(dbManager.getDispatchById(id));
    } catch (Exception e) {
      dbManager.recordDatabaseFailure(id, safeTarget, e.getMessage());
      throw new NotificationDeliveryException(e.getMessage(), e);
    }
  }

  public List<NotificationResponse> getHistory() {
    return dbManager.getHistory().stream().map(NotificationResponse::from).toList();
  }

  public NotificationResponse getLatestState() {
    return NotificationResponse.from(dbManager.getLatestState());
  }
}