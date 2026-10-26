package com.example.homework.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.example.homework.notification.dto.NotificationRequest;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.repository.NotificationRepository;

@SpringBootTest
public class NotificationServiceIntegrationTest {

  @Autowired
  private NotificationService notificationService;

  @Autowired
  private NotificationRepository repository;

  @BeforeEach
  void cleanDatabase() {
    repository.deleteAll();
  }

  @Test
  public void emailSuccessIsStoredAsSent() {
    NotificationResponse response = notificationService.processNotification(new NotificationRequest(NotificationChannel.EMAIL, "buyer@example.com", "hello"));

    assertThat(response.status()).isEqualTo(NotificationStatus.SENT);
    assertThat(notificationService.getHistory()).hasSize(1);
  }

  @Test
  public void blockedTargetFailsBeforeDispatchIsInserted() {
    try {
      notificationService.processNotification(new NotificationRequest(NotificationChannel.SMS, "blocked-user@example.com", "hello"));
      fail("Expected blocked target to fail");
    } catch (RecipientBlockedException ex) {
      assertThat(ex.getMessage()).isEqualTo("Recipient is blocked.");
    }

    assertThat(notificationService.getHistory()).isEmpty();
  }

  @Test
  public void threeFailuresOpenCircuitBreakerForNextAttempt() {
    for (int i = 0; i < 3; i++) {
      try {
        notificationService.processNotification(new NotificationRequest(NotificationChannel.EMAIL, "error-user@example.com", "boom"));
        fail("Expected email failure");
      } catch (NotificationDeliveryException ex) {
        assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
      }
    }

    try {
      notificationService.processNotification(new NotificationRequest(NotificationChannel.SMS, "ok-user@example.com", "hello"));
      fail("Expected circuit breaker to reject the request");
    } catch (CircuitBreakerOpenException ex) {
      assertThat(ex.getMessage()).isEqualTo("Circuit breaker OPEN via database state.");
    }

    // the rejected attempt is not stored: history holds only the three failures
    assertThat(notificationService.getHistory())
        .hasSize(3)
        .allMatch(n -> n.status() == NotificationStatus.FAILED);
  }
}