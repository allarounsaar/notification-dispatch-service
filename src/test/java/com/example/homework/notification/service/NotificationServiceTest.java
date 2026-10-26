package com.example.homework.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.example.homework.notification.config.NotificationProperties;
import com.example.homework.notification.dto.NotificationRequest;
import com.example.homework.notification.dto.NotificationResponse;
import com.example.homework.notification.exception.CircuitBreakerOpenException;
import com.example.homework.notification.exception.NotificationDeliveryException;
import com.example.homework.notification.exception.RateLimitExceededException;
import com.example.homework.notification.exception.RecipientBlockedException;
import com.example.homework.notification.model.Notification;
import com.example.homework.notification.model.NotificationChannel;
import com.example.homework.notification.model.NotificationStatus;
import com.example.homework.notification.repository.NotificationRepository;
import com.example.homework.notification.sender.NotificationSender;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

  private static final Instant NOW = Instant.parse("2026-01-01T12:00:00Z");

  private static final NotificationProperties PROPERTIES =
      new NotificationProperties(3, Duration.ofMinutes(1), 3, Duration.ofSeconds(30));

  @Mock
  private NotificationRepository repository;

  @Mock
  private BlockedRecipientService blockedRecipientService;

  private NotificationSender emailSender;

  private NotificationService service;

  @BeforeEach
  void setUp() {
    emailSender = sender(NotificationChannel.EMAIL);
    service = newService(List.of(emailSender, sender(NotificationChannel.SMS), sender(NotificationChannel.PUSH)));
  }

  @Test
  void constructor_ChannelWithoutSender_ThrowsIllegalStateException() {
    assertThatThrownBy(() -> newService(List.of(sender(NotificationChannel.EMAIL))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageStartingWith("Missing sender");
  }

  @Test
  void constructor_TwoSendersForOneChannel_ThrowsIllegalStateException() {
    assertThatThrownBy(() -> newService(List.of(sender(NotificationChannel.EMAIL), sender(NotificationChannel.EMAIL))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Multiple senders for channel EMAIL");
  }

  @Test
  void processNotification_OpenCircuitBreaker_ThrowsBeforeRecipientChecks() throws Exception {
    given(repository.hasLastSendsAllFailedSince(NotificationChannel.EMAIL, 3, NOW.minusSeconds(30))).willReturn(true);

    assertThatThrownBy(() -> service.processNotification(email("a@b.com")))
        .isInstanceOf(CircuitBreakerOpenException.class);

    verifyNoInteractions(blockedRecipientService);
    verify(emailSender, never()).send(any(), any());
    verify(repository, never()).save(any());
  }

  @Test
  void processNotification_BlockedRecipient_ThrowsWithoutStoring() {
    given(blockedRecipientService.isBlocked("a@b.com")).willReturn(true);

    assertThatThrownBy(() -> service.processNotification(email("a@b.com")))
        .isInstanceOf(RecipientBlockedException.class);

    verify(repository, never()).save(any());
  }

  @Test
  void processNotification_RateLimitReachedWithinWindow_ThrowsWithoutStoring() {
    given(repository.countByTargetAndCreatedAtGreaterThanEqual("a@b.com", NOW.minus(Duration.ofMinutes(1))))
        .willReturn(3L);

    assertThatThrownBy(() -> service.processNotification(email("a@b.com")))
        .isInstanceOf(RateLimitExceededException.class);

    verify(repository, never()).save(any());
  }

  @Test
  void processNotification_SuccessfulSend_StoresSentWithTrimmedTarget() throws Exception {
    given(repository.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

    NotificationResponse response = service.processNotification(email("  a@b.com "));

    verify(emailSender).send("a@b.com", "hi");
    assertThat(response.status()).isEqualTo(NotificationStatus.SENT);
    assertThat(response.target()).isEqualTo("a@b.com");
    assertThat(response.createdAt()).isEqualTo(NOW);
  }

  @Test
  void processNotification_FailedSend_StoresFailedAndThrows() throws Exception {
    given(repository.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));
    willThrow(new RuntimeException("SMTP Timeout")).given(emailSender).send("a@b.com", "hi");

    assertThatThrownBy(() -> service.processNotification(email("a@b.com")))
        .isInstanceOf(NotificationDeliveryException.class)
        .hasMessage("SMTP Timeout");

    ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
    verify(repository, times(2)).save(saved.capture());
    assertThat(saved.getValue().status()).isEqualTo(NotificationStatus.FAILED);
    assertThat(saved.getValue().message()).isEqualTo("SMTP Timeout");
  }

  @Test
  void getHistory_ClientSort_IgnoresIt() {
    given(repository.findAllByOrderByIdDesc(PageRequest.of(2, 10))).willReturn(Page.empty());

    service.getHistory(PageRequest.of(2, 10, Sort.by("target")));

    verify(repository).findAllByOrderByIdDesc(PageRequest.of(2, 10));
  }

  private NotificationService newService(List<NotificationSender> senders) {
    return new NotificationService(
        repository, blockedRecipientService, senders, PROPERTIES, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private static NotificationSender sender(NotificationChannel channel) {
    NotificationSender sender = mock(NotificationSender.class);
    given(sender.channel()).willReturn(channel);
    return sender;
  }

  private static NotificationRequest email(String target) {
    return new NotificationRequest(NotificationChannel.EMAIL, target, "hi");
  }
}
