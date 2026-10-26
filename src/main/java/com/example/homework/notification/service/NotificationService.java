package com.example.homework.notification.service;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.InvalidNotificationRequestException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RateLimitExceededException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.handler.NotificationHandler;
import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.repository.NotificationRepository;

@Service
public class NotificationService {

  private static final int RATE_LIMIT_PER_MINUTE = 3;
  private static final int CIRCUIT_BREAKER_FAILURE_THRESHOLD = 3;

  private final Map<NotificationChannel, NotificationHandler> handlers = new EnumMap<>(NotificationChannel.class);

  private final NotificationRepository repository;

  public NotificationService(NotificationRepository repository, List<NotificationHandler> handlers) {
    this.repository = repository;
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

    if (isRecipientBlocked(safeTarget)) {
      throw new RecipientBlockedException("Recipient is blocked.");
    }

    if (isRateLimited(safeTarget)) {
      throw new RateLimitExceededException("Rate limit exceeded for recipient.");
    }

    Notification notification = repository.save(Notification.create(channel, safeTarget, safePayload));

    if (repository.hasLastSendsAllFailed(CIRCUIT_BREAKER_FAILURE_THRESHOLD)) {
      repository.save(notification.withStatus(NotificationStatus.REJECTED, "Circuit breaker OPEN via database state."));
      throw new CircuitBreakerOpenException("Circuit breaker OPEN via database state.");
    }

    NotificationHandler handler = handlers.get(channel);

    try {
      handler.execute(safeTarget, safePayload);
      return NotificationResponse.from(repository.save(notification.withStatus(NotificationStatus.SENT, "SENT")));
    } catch (Exception e) {
      repository.save(notification.withStatus(NotificationStatus.FAILED, e.getMessage()));
      throw new NotificationDeliveryException(e.getMessage(), e);
    }
  }

  public List<NotificationResponse> getHistory() {
    return repository.findTop20ByOrderByIdDesc().stream().map(NotificationResponse::from).toList();
  }

  public NotificationResponse getLatestState() {
    return NotificationResponse.from(repository.findFirstByOrderByIdDesc().orElse(null));
  }

  private boolean isRecipientBlocked(String target) {
    return target.toLowerCase().contains("blocked");
  }

  private boolean isRateLimited(String target) {
    Instant oneMinuteAgo = Instant.now().minus(Duration.ofMinutes(1));
    return repository.countByTargetAndCreatedAtGreaterThanEqual(target, oneMinuteAgo) >= RATE_LIMIT_PER_MINUTE;
  }
}