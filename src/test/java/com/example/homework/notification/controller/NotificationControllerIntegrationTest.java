package com.example.homework.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.repository.NotificationRepository;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationControllerIntegrationTest {

  @Autowired
  private MockMvcTester mvc;

  @Autowired
  private NotificationRepository repository;

  @MockitoBean
  private Clock clock;

  private Instant now = Instant.parse("2026-01-01T12:00:00Z");

  @BeforeEach
  void setUp() {
    repository.deleteAll();
    given(clock.instant()).willAnswer(invocation -> now);
  }

  @ParameterizedTest
  @EnumSource(NotificationChannel.class)
  void send_AnyChannel_Returns201AndStoresSent(NotificationChannel channel) {
    MvcTestResult result = send(channel, "buyer@example.com");

    assertThat(result).hasStatus(HttpStatus.CREATED);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("SENT");
    assertThat(repository.findAll()).singleElement()
        .satisfies(n -> assertThat(n.status()).isEqualTo(NotificationStatus.SENT));
  }

  @Test
  void send_DeliveryFailure_Returns502AndStoresFailed() {
    MvcTestResult result = send(NotificationChannel.EMAIL, "error-user@example.com");

    assertThat(result).hasStatus(HttpStatus.BAD_GATEWAY);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery failed: SMTP Timeout");
    assertThat(repository.findAll()).singleElement()
        .satisfies(n -> assertThat(n.status()).isEqualTo(NotificationStatus.FAILED))
        .satisfies(n -> assertThat(n.message()).isEqualTo("SMTP Timeout"));
  }

  @Test
  void send_ThreeConsecutiveFailures_Returns503WithoutStoring() {
    failEmail("error-user@example.com", 3);

    MvcTestResult result = send(NotificationChannel.EMAIL, "ok-user@example.com");

    assertThat(result).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Circuit breaker open for EMAIL.");
    assertThat(repository.findAll()).hasSize(3).allMatch(n -> n.status() == NotificationStatus.FAILED);
  }

  @Test
  void send_SuccessBetweenFailures_KeepsCircuitBreakerClosed() {
    failEmail("error-user@example.com", 2);
    sendOk(NotificationChannel.EMAIL, "ok-user@example.com");
    failEmail("error-user-2@example.com", 1);

    assertThat(send(NotificationChannel.EMAIL, "other-user@example.com")).hasStatus(HttpStatus.CREATED);
  }

  @Test
  void send_OpenDurationPassed_LetsTrialThroughAndCloses() {
    failEmail("error-user@example.com", 3);
    now = now.plusSeconds(29);
    assertThat(send(NotificationChannel.EMAIL, "ok-user@example.com")).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);

    now = now.plusSeconds(2);
    sendOk(NotificationChannel.EMAIL, "ok-user@example.com");
    sendOk(NotificationChannel.EMAIL, "other-user@example.com");
  }

  @Test
  void send_FailedTrialRequest_ReopensCircuitBreaker() {
    failEmail("error-user@example.com", 3);
    now = now.plusSeconds(31);

    failEmail("error-user-2@example.com", 1);

    assertThat(send(NotificationChannel.EMAIL, "ok-user@example.com")).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void send_OpenCircuitBreakerForEmail_StillSendsSms() {
    failEmail("error-user@example.com", 3);

    sendOk(NotificationChannel.SMS, "ok-user@example.com");
    assertThat(send(NotificationChannel.EMAIL, "ok-user@example.com")).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void send_RateLimitReached_Returns429WithoutStoring() {
    sendSms("busy-user@example.com", 3);

    MvcTestResult result = send(NotificationChannel.SMS, "busy-user@example.com");

    assertThat(result).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Rate limit exceeded for recipient.");
    assertThat(repository.findAll()).hasSize(3);
  }

  @Test
  void send_OtherRecipientRateLimited_Returns201() {
    sendSms("busy-user@example.com", 3);

    sendOk(NotificationChannel.SMS, "other-user@example.com");
  }

  @Test
  void send_ExactlyWindowElapsed_Returns429() {
    sendSms("busy-user@example.com", 3);
    now = now.plusSeconds(60);

    assertThat(send(NotificationChannel.SMS, "busy-user@example.com")).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
  }

  @Test
  void send_WindowPassed_Returns201() {
    sendSms("busy-user@example.com", 3);
    now = now.plusSeconds(61);

    sendOk(NotificationChannel.SMS, "busy-user@example.com");
  }

  @Test
  void history_PageSize_ReturnsPagesNewestFirst() {
    sendThreeNotifications();

    MvcTestResult firstPage = history("?size=2");

    assertThat(firstPage).hasStatusOk();
    assertThat(firstPage).bodyJson().extractingPath("$.content[*].target")
        .asArray().containsExactly("third@example.com", "second@example.com");
    assertThat(firstPage).bodyJson().extractingPath("$.page.totalElements").isEqualTo(3);

    assertThat(history("?size=2&page=1")).bodyJson().extractingPath("$.content[*].target")
        .asArray().containsExactly("first@example.com");
  }

  @Test
  void history_NoOrTooLargeSize_UsesTwentyAndCapsAtHundred() {
    assertThat(history("")).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    assertThat(history("?size=1000")).bodyJson().extractingPath("$.page.size").isEqualTo(100);
  }

  @Test
  void history_ClientSort_KeepsNewestFirst() {
    sendThreeNotifications();

    assertThat(history("?sort=target,asc")).bodyJson().extractingPath("$.content[0].target")
        .isEqualTo("third@example.com");
  }

  private void sendThreeNotifications() {
    sendOk(NotificationChannel.SMS, "first@example.com");
    sendOk(NotificationChannel.SMS, "second@example.com");
    sendOk(NotificationChannel.SMS, "third@example.com");
  }

  private void sendSms(String target, int times) {
    for (int i = 0; i < times; i++) {
      sendOk(NotificationChannel.SMS, target);
    }
  }

  private void failEmail(String target, int times) {
    for (int i = 0; i < times; i++) {
      assertThat(send(NotificationChannel.EMAIL, target)).hasStatus(HttpStatus.BAD_GATEWAY);
    }
  }

  private void sendOk(NotificationChannel channel, String target) {
    assertThat(send(channel, target)).hasStatus(HttpStatus.CREATED);
  }

  private MvcTestResult send(NotificationChannel channel, String target) {
    return mvc.post().uri("/api/v1/notifications").contentType(MediaType.APPLICATION_JSON)
        .content("{\"channel\":\"%s\",\"target\":\"%s\",\"payload\":\"hi\"}".formatted(channel, target))
        .exchange();
  }

  private MvcTestResult history(String query) {
    return mvc.get().uri("/api/v1/notifications" + query).exchange();
  }
}
