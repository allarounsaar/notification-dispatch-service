package com.example.homework.notification.service;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.example.homework.notification.config.NotificationProperties;
import com.example.homework.notification.dto.NotificationRequest;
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

  private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

  private final Map<NotificationChannel, NotificationHandler> handlers = new EnumMap<>(NotificationChannel.class);

  private final NotificationRepository repository;

  private final NotificationProperties properties;

  private final Clock clock;

  public NotificationService(
      NotificationRepository repository, List<NotificationHandler> handlers, NotificationProperties properties,
      Clock clock) {
    this.repository = repository;
    this.properties = properties;
    this.clock = clock;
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

  public NotificationResponse processNotification(NotificationRequest request) {
    NotificationChannel channel = request.channel();
    String target = request.target().strip();
    String payload = request.payload();

    validateCircuitBreakerClosed(channel);
    validateRecipientNotBlocked(target);
    validateRecipientRateLimit(target);

    Notification notification = repository.save(Notification.create(channel, target, payload, clock.instant()));
    Notification sent = send(notification);

    return NotificationResponse.from(sent);
  }

  public List<NotificationResponse> getHistory() {
    return repository.findTop20ByOrderByIdDesc().stream().map(NotificationResponse::from).toList();
  }

  public NotificationResponse getLatestState() {
    return NotificationResponse.from(repository.findFirstByOrderByIdDesc().orElse(null));
  }

  private void validateRecipientNotBlocked(String target) {
    if (target.toLowerCase().contains("blocked")) {
      throw new RecipientBlockedException("Recipient is blocked.");
    }
  }

  private void validateRecipientRateLimit(String target) {
    Instant windowStart = clock.instant().minus(properties.rateLimitWindow());
    if (repository.countByTargetAndCreatedAtGreaterThanEqual(target, windowStart) >= properties.rateLimitMaxRequests()) {
      throw new RateLimitExceededException("Rate limit exceeded for recipient.");
    }
  }

  private void validateCircuitBreakerClosed(NotificationChannel channel) {
    Instant openSince = clock.instant().minus(properties.circuitBreakerOpenDuration());
    if (repository.hasLastSendsAllFailedSince(channel, properties.circuitBreakerFailureThreshold(), openSince)) {
      log.warn("Circuit breaker open for {}, rejecting notification", channel);
      throw new CircuitBreakerOpenException("Circuit breaker open for " + channel + ".");
    }
  }

  private Notification send(Notification notification) {
    try {
      NotificationHandler handler = handlers.get(notification.channel());
      handler.execute(notification.target(), notification.payload());
      return repository.save(notification.withStatus(NotificationStatus.SENT, "SENT", clock.instant()));
    } catch (Exception e) {
      repository.save(notification.withStatus(NotificationStatus.FAILED, e.getMessage(), clock.instant()));
      throw new NotificationDeliveryException(e.getMessage(), e);
    }
  }
}
