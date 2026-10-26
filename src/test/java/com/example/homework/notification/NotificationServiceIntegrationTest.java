package com.example.homework.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.service.NotificationService;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
public class NotificationServiceIntegrationTest {

  @Autowired
  private NotificationService notificationService;

  @Test
  public void emailSuccessIsStoredAsSent() throws Exception {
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
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("Business Rule Violation: User is blacklisted or rate-limited by DB policy.");
    } catch (Exception ex) {
      fail("Expected RuntimeException but got: " + ex.getClass().getName());
    }

    assertThat(notificationService.getHistory()).isEmpty();
  }

  @Test
  public void threeFailuresOpenCircuitBreakerForNextAttempt() {
    for (int i = 0; i < 3; i++) {
      try {
        notificationService.processNotification(NotificationChannel.EMAIL, "error-user@example.com", "boom");
        fail("Expected email failure");
      } catch (RuntimeException ex) {
        assertThat(ex.getMessage()).isEqualTo("SMTP Timeout");
      } catch (Exception ex) {
        fail("Expected RuntimeException but got: " + ex.getClass().getName());
      }
    }

    try {
      notificationService.processNotification(NotificationChannel.SMS, "ok-user@example.com", "hello");
      fail("Expected circuit breaker to reject the request");
    } catch (RuntimeException ex) {
      assertThat(ex.getMessage()).isEqualTo("Circuit breaker OPEN via database state.");
    } catch (Exception ex) {
      fail("Expected RuntimeException but got: " + ex.getClass().getName());
    }

    NotificationResponse latest = notificationService.getLatestState();
    assertThat(latest.status()).isEqualTo(NotificationStatus.REJECTED);
    assertThat(latest.failureCount()).isEqualTo(3);
    assertThat(latest.dispatchCount()).isEqualTo(4);
  }
}