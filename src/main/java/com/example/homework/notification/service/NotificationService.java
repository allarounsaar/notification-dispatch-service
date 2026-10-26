package com.example.homework.notification.service;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.homework.notification.config.NotificationProperties;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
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

  private final Map<NotificationChannel, NotificationHandler> handlers = new EnumMap<>(NotificationChannel.class);

  private final NotificationRepository repository;

  private final NotificationProperties properties;

  public NotificationService(
      NotificationRepository repository, List<NotificationHandler> handlers, NotificationProperties properties) {
    this.repository = repository;
    this.properties = properties;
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

    String safeTarget = target.trim();
    String safePayload = payload != null ? payload : "";

    if (isRecipientBlocked(safeTarget)) {
      throw new RecipientBlockedException("Recipient is blocked.");
    }

    if (isRateLimited(safeTarget)) {
      throw new RateLimitExceededException("Rate limit exceeded for recipient.");
    }

    Notification notification = repository.save(Notification.create(channel, safeTarget, safePayload));

    if (repository.hasLastSendsAllFailed(properties.circuitBreakerFailureThreshold())) {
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
    Instant windowStart = Instant.now().minus(properties.rateLimitWindow());
    return repository.countByTargetAndCreatedAtGreaterThanEqual(target, windowStart) >= properties.rateLimitMaxRequests();
  }
}