package com.example.homework.notification.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.example.homework.notification.repository.NotificationRepository;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationControllerTest {

  @Autowired
  private MockMvcTester mvc;

  @Autowired
  private NotificationRepository repository;

  @BeforeEach
  void setUp() {
    repository.deleteAll();
    for (String target : new String[] {"first@example.com", "second@example.com", "third@example.com"}) {
      mvc.post().uri("/api/v1/notifications").contentType(MediaType.APPLICATION_JSON)
          .content("{\"channel\":\"SMS\",\"target\":\"%s\",\"payload\":\"hi\"}".formatted(target))
          .exchange();
    }
  }

  @Test
  void historyIsPagedNewestFirst() {
    MvcTestResult firstPage = history("?size=2");

    assertThat(firstPage).hasStatusOk();
    assertThat(firstPage).bodyJson().extractingPath("$.content[*].target")
        .asArray().containsExactly("third@example.com", "second@example.com");
    assertThat(firstPage).bodyJson().extractingPath("$.page.totalElements").isEqualTo(3);

    assertThat(history("?size=2&page=1")).bodyJson().extractingPath("$.content[*].target")
        .asArray().containsExactly("first@example.com");
  }

  @Test
  void historyDefaultsToTwentyAndCapsPageSizeAtHundred() {
    assertThat(history("")).bodyJson().extractingPath("$.page.size").isEqualTo(20);
    assertThat(history("?size=1000")).bodyJson().extractingPath("$.page.size").isEqualTo(100);
  }

  @Test
  void clientSortIsIgnored() {
    assertThat(history("?sort=target,asc")).bodyJson().extractingPath("$.content[0].target")
        .isEqualTo("third@example.com");
  }

  private MvcTestResult history(String query) {
    return mvc.get().uri("/api/v1/notifications" + query).exchange();
  }
}
