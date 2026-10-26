package com.example.homework.notification.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.json.JsonMapper;

import com.example.homework.notification.model.NotificationChannel;

@SpringBootTest
class LegacyNotificationRequestTest {

  @Autowired
  private JsonMapper mapper;

  @Test
  void channelIsCaseInsensitive() {
    LegacyNotificationRequest request = mapper.readValue(
        "{\"channel\":\"email\",\"target\":\"a@b.com\",\"payload\":\"hi\"}", LegacyNotificationRequest.class);

    assertThat(request.getChannel()).isEqualTo(NotificationChannel.EMAIL);
  }

  @Test
  void unsupportedChannelIsRejected() {
    assertThatThrownBy(() -> mapper.readValue(
        "{\"channel\":\"FAX\",\"target\":\"a@b.com\",\"payload\":\"hi\"}", LegacyNotificationRequest.class))
        .isInstanceOf(InvalidFormatException.class)
        .hasMessageContaining("FAX");
  }
}
