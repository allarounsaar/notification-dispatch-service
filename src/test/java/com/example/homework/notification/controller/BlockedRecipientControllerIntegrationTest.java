package com.example.homework.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.homework.notification.repository.BlockedRecipientRepository;
import com.example.homework.notification.repository.NotificationRepository;

@SpringBootTest
@AutoConfigureMockMvc
class BlockedRecipientControllerIntegrationTest {

  @Autowired
  private MockMvcTester mvc;

  @Autowired
  private BlockedRecipientRepository blockedRecipientRepository;

  @Autowired
  private NotificationRepository notificationRepository;

  @BeforeEach
  void cleanDatabase() {
    blockedRecipientRepository.deleteAll();
    notificationRepository.deleteAll();
  }

  @Test
  void block_NewRecipient_RejectsSendsUntilUnblocked() {
    MvcTestResult blocked = post("/api/v1/blocked-recipients", "{\"target\":\"a@b.com\",\"reason\":\"spam\"}");
    assertThat(blocked).hasStatus(HttpStatus.CREATED);
    assertThat(blocked).bodyJson().extractingPath("$.target").isEqualTo("a@b.com");
    String id = blockedRecipientRepository.findAll().getFirst().id().toString();

    MvcTestResult rejected = sendEmail("a@b.com");
    assertThat(rejected).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
    assertThat(rejected).bodyJson().extractingPath("$.detail").isEqualTo("Recipient is blocked.");
    assertThat(notificationRepository.findAll()).isEmpty();

    assertThat(mvc.delete().uri("/api/v1/blocked-recipients/{id}", id).exchange()).hasStatus(HttpStatus.NO_CONTENT);
    assertThat(sendEmail("a@b.com")).hasStatus(HttpStatus.CREATED);
  }

  @Test
  void block_MixedCaseTarget_RejectsSendsIgnoringCaseAndSpaces() {
    post("/api/v1/blocked-recipients", "{\"target\":\"Someone@Example.com\"}");

    assertThat(sendEmail("  someone@example.COM ")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
  }

  @Test
  void send_TargetNotOnBlocklist_Returns201() {
    assertThat(sendEmail("blocked-user@example.com")).hasStatus(HttpStatus.CREATED);
  }

  @Test
  void block_AlreadyBlockedTarget_Returns409() {
    post("/api/v1/blocked-recipients", "{\"target\":\"a@b.com\"}");

    MvcTestResult result = post("/api/v1/blocked-recipients", "{\"target\":\"A@B.com\"}");

    assertThat(result).hasStatus(HttpStatus.CONFLICT);
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Recipient is already blocked.");
  }

  @Test
  void list_BlockedRecipient_ReturnsIt() {
    post("/api/v1/blocked-recipients", "{\"target\":\"a@b.com\"}");

    assertThat(mvc.get().uri("/api/v1/blocked-recipients").exchange())
        .hasStatusOk()
        .bodyJson().extractingPath("$[0].target").isEqualTo("a@b.com");
  }

  @Test
  void block_BlankTarget_Returns400() {
    assertThat(post("/api/v1/blocked-recipients", "{\"target\":\" \"}")).hasStatus(HttpStatus.BAD_REQUEST);
  }

  private MvcTestResult sendEmail(String target) {
    return post("/api/v1/notifications", "{\"channel\":\"EMAIL\",\"target\":\"%s\",\"payload\":\"hi\"}".formatted(target));
  }

  private MvcTestResult post(String uri, String body) {
    return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
  }
}
