package com.example.homework.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.service.NotificationService;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class NotificationServiceIntegrationTest {

  @Autowired
  private NotificationService notificationService;

  @Test
  public void emailSuccessIsStoredAsSent() {
    NotificationResponse response = notificationService.processNotification(NotificationChannel.EMAIL, "buyer@example.com", "hello");

    assertThat(response.status()).isEqualTo(NotificationStatus.SENT);
    assertThat(response.dispatchCount()).isEqualTo(1);
    assertThat(response.failureCount()).isZero();
    assertThat(notificationService.getHistory()).hasSize(1);
  }

  @Test
  public void blockedTargetFailsBeforeDispatchIsInserted() {
    try {
      notificationService.processNotification(NotificationChannel.SMS, "blocked-user@example.com", "hello");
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
        notificationService.processNotification(NotificationChannel.EMAIL, "error-user@example.com", "boom");
        fail("Expected email failure");
      } catch (NotificationDeliveryException ex) {
        assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
      }
    }

    try {
      notificationService.processNotification(NotificationChannel.SMS, "ok-user@example.com", "hello");
      fail("Expected circuit breaker to reject the request");
    } catch (CircuitBreakerOpenException ex) {
      assertThat(ex.getMessage()).isEqualTo("Circuit breaker OPEN via database state.");
    }

    NotificationResponse latest = notificationService.getLatestState();
    assertThat(latest.status()).isEqualTo(NotificationStatus.REJECTED);
    assertThat(latest.failureCount()).isEqualTo(3);
    assertThat(latest.dispatchCount()).isEqualTo(4);
  }
}