package com.example.homework.notification.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.homework.notification.controller.NotificationController;
import com.example.homework.notification.service.NotificationService;

@WebMvcTest(NotificationController.class)
class GlobalExceptionHandlerTest {

  private static final String VALID_BODY = "{\"channel\":\"EMAIL\",\"target\":\"a@b.com\",\"payload\":\"hi\"}";

  @Autowired
  private MockMvcTester mvc;

  @MockitoBean
  private NotificationService notificationService;

  @Test
  void unsupportedChannelReturns400WithAllowedValues() {
    MvcTestResult result = post("{\"channel\":\"FAX\",\"target\":\"a@b.com\",\"payload\":\"hi\"}");

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.detail")
        .isEqualTo("Unsupported channel: FAX. Allowed values: [EMAIL, SMS, PUSH]");
  }

  @Test
  void missingFieldsReturn400ListingEachField() {
    MvcTestResult result = post("{}");

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.detail")
        .isEqualTo("channel: must not be null; payload: must not be blank; target: must not be blank");
  }

  @Test
  void blankTargetReturns400() {
    MvcTestResult result = post("{\"channel\":\"SMS\",\"target\":\"   \",\"payload\":\"hi\"}");

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("target: must not be blank");
  }

  @Test
  void oversizedValuesReturn400() {
    String target = "a".repeat(256);
    String payload = "p".repeat(10_001);

    MvcTestResult result = post("{\"channel\":\"SMS\",\"target\":\"%s\",\"payload\":\"%s\"}".formatted(target, payload));

    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.detail")
        .isEqualTo("payload: size must be between 0 and 10000; target: size must be between 0 and 255");
  }

  @Test
  void serviceExceptionsMapToStatusCodes() {
    assertStatusFor(new RecipientBlockedException("Recipient is blocked."), HttpStatus.UNPROCESSABLE_CONTENT);
    assertStatusFor(new RateLimitExceededException("Rate limit exceeded for recipient."), HttpStatus.TOO_MANY_REQUESTS);
    assertStatusFor(new CircuitBreakerOpenException("Circuit breaker OPEN via database state."), HttpStatus.SERVICE_UNAVAILABLE);
    assertStatusFor(new NotificationDeliveryException("SMTP Timeout", new RuntimeException()), HttpStatus.BAD_GATEWAY);
  }

  @Test
  void unexpectedErrorHidesDetails() {
    willThrow(new IllegalStateException("db password=secret")).given(notificationService).processNotification(any());

    MvcTestResult result = post(VALID_BODY);

    assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Unexpected error.");
  }

  private void assertStatusFor(RuntimeException exception, HttpStatus expected) {
    willThrow(exception).given(notificationService).processNotification(any());

    MvcTestResult result = post(VALID_BODY);

    assertThat(result).hasStatus(expected);
    assertThat(result).bodyJson().extractingPath("$.detail").asString().contains(exception.getMessage());
  }

  private MvcTestResult post(String body) {
    return mvc.post().uri("/api/v1/notifications").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
  }
}
