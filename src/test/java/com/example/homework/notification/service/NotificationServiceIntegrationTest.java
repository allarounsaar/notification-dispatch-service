package com.example.homework.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.BDDMockito.given;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.example.homework.notification.dto.BlockedRecipientRequest;
import com.example.homework.notification.dto.NotificationRequest;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RateLimitExceededException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.repository.BlockedRecipientRepository;
import com.example.homework.notification.repository.NotificationRepository;

@SpringBootTest
public class NotificationServiceIntegrationTest {

  @Autowired
  private NotificationService notificationService;

  @Autowired
  private NotificationRepository repository;

  @Autowired
  private BlockedRecipientService blockedRecipientService;

  @Autowired
  private BlockedRecipientRepository blockedRecipientRepository;

  @MockitoBean
  private Clock clock;

  private Instant now = Instant.parse("2026-01-01T12:00:00Z");

  @BeforeEach
  void setUp() {
    repository.deleteAll();
    blockedRecipientRepository.deleteAll();
    given(clock.instant()).willAnswer(invocation -> now);
  }

  @Test
  public void emailSuccessIsStoredAsSent() {
    NotificationResponse response = notificationService.processNotification(new NotificationRequest(NotificationChannel.EMAIL, "buyer@example.com", "hello"));

    assertThat(response.status()).isEqualTo(NotificationStatus.SENT);
    assertThat(notificationService.getHistory()).hasSize(1);
  }

  @Test
  public void blockedTargetFailsBeforeDispatchIsInserted() {
    blockedRecipientService.block(new BlockedRecipientRequest("blocked-user@example.com", "spam complaint"));

    try {
      notificationService.processNotification(new NotificationRequest(NotificationChannel.SMS, "blocked-user@example.com", "hello"));
      fail("Expected blocked target to fail");
    } catch (RecipientBlockedException ex) {
      assertThat(ex.getMessage()).isEqualTo("Recipient is blocked.");
    }

    assertThat(notificationService.getHistory()).isEmpty();
  }

  @Test
  void blockedTargetMatchesIgnoringCase() {
    blockedRecipientService.block(new BlockedRecipientRequest("Someone@Example.com", null));

    assertThatThrownBy(() -> sendEmail("  someone@example.COM "))
        .isInstanceOf(RecipientBlockedException.class);
  }

  @Test
  void unblockedTargetCanReceiveAgain() {
    var blocked = blockedRecipientService.block(new BlockedRecipientRequest("someone@example.com", null));
    blockedRecipientService.unblock(blocked.id());

    sendEmail("someone@example.com");

    assertThat(notificationService.getHistory()).hasSize(1);
  }

  @Test
  void targetNotOnBlocklistIsNotBlocked() {
    sendEmail("blocked-user@example.com");

    assertThat(notificationService.getHistory()).hasSize(1);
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
      notificationService.processNotification(new NotificationRequest(NotificationChannel.EMAIL, "ok-user@example.com", "hello"));
      fail("Expected circuit breaker to reject the request");
    } catch (CircuitBreakerOpenException ex) {
      assertThat(ex.getMessage()).isEqualTo("Circuit breaker open for EMAIL.");
    }

    // the rejected attempt is not stored: history holds only the three failures
    assertThat(notificationService.getHistory())
        .hasSize(3)
        .allMatch(n -> n.status() == NotificationStatus.FAILED);
  }

  @Test
  void circuitBreakerLetsRequestThroughAfterOpenDurationAndCloses() {
    failEmail("error-user@example.com", 3);
    now = now.plusSeconds(29);
    assertThatThrownBy(() -> sendEmail("ok-user@example.com")).isInstanceOf(CircuitBreakerOpenException.class);

    now = now.plusSeconds(2);
    sendEmail("ok-user@example.com");
    sendEmail("other-user@example.com");

    assertThat(notificationService.getHistory()).hasSize(5);
  }

  @Test
  void circuitBreakerReopensWhenTrialRequestFails() {
    failEmail("error-user@example.com", 3);
    now = now.plusSeconds(31);

    failEmail("error-user-2@example.com", 1);

    assertThatThrownBy(() -> sendEmail("ok-user@example.com")).isInstanceOf(CircuitBreakerOpenException.class);
  }

  @Test
  void circuitBreakerIsPerChannel() {
    failEmail("error-user@example.com", 3);

    sendSms("ok-user@example.com", 1);

    assertThatThrownBy(() -> sendEmail("ok-user@example.com")).isInstanceOf(CircuitBreakerOpenException.class);
  }

  @Test
  void fourthRequestWithinWindowIsRejectedWithoutStoring() {
    sendSms("busy-user@example.com", 3);

    assertThatThrownBy(() -> sendSms("busy-user@example.com", 1))
        .isInstanceOf(RateLimitExceededException.class)
        .hasMessage("Rate limit exceeded for recipient.");
    assertThat(notificationService.getHistory()).hasSize(3);
  }

  @Test
  void rateLimitIsPerRecipient() {
    sendSms("busy-user@example.com", 3);

    sendSms("other-user@example.com", 1);

    assertThat(notificationService.getHistory()).hasSize(4);
  }

  @Test
  void rateLimitStillAppliesAtWindowEdge() {
    sendSms("busy-user@example.com", 3);
    now = now.plusSeconds(60);

    assertThatThrownBy(() -> sendSms("busy-user@example.com", 1)).isInstanceOf(RateLimitExceededException.class);
  }

  @Test
  void rateLimitResetsAfterWindow() {
    sendSms("busy-user@example.com", 3);
    now = now.plusSeconds(61);

    sendSms("busy-user@example.com", 1);

    assertThat(notificationService.getHistory()).hasSize(4);
  }

  private void failEmail(String target, int times) {
    for (int i = 0; i < times; i++) {
      assertThatThrownBy(() -> notificationService.processNotification(
          new NotificationRequest(NotificationChannel.EMAIL, target, "boom")))
          .isInstanceOf(NotificationDeliveryException.class);
    }
  }

  private void sendEmail(String target) {
    notificationService.processNotification(new NotificationRequest(NotificationChannel.EMAIL, target, "hello"));
  }

  private void sendSms(String target, int times) {
    for (int i = 0; i < times; i++) {
      notificationService.processNotification(new NotificationRequest(NotificationChannel.SMS, target, "hello"));
    }
  }
}
